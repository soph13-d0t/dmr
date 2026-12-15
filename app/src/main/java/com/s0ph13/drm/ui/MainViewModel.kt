package com.s0ph13.drm.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.s0ph13.drm.App
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.Bookmark
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.HistoryEntry
import com.s0ph13.drm.data.Status
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    SCHEDULED("Scheduled"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

fun List<DownloadItem>.filterDownloads(query: String, filter: DownloadFilter): List<DownloadItem> {
    val needle = query.trim().lowercase()
    return filter { item ->
        val matchesQuery = needle.isEmpty() ||
            item.fileName.lowercase().contains(needle) ||
            item.url.lowercase().contains(needle)
        val matchesFilter = when (filter) {
            DownloadFilter.ALL -> true
            DownloadFilter.ACTIVE -> item.status == Status.QUEUED || item.status == Status.DOWNLOADING
            DownloadFilter.SCHEDULED -> item.status == Status.SCHEDULED
            DownloadFilter.PAUSED -> item.status == Status.PAUSED
            DownloadFilter.COMPLETED -> item.status == Status.COMPLETED
            DownloadFilter.FAILED -> item.status == Status.FAILED
        }
        matchesQuery && matchesFilter
    }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app as App
    private val engine get() = container.engine

    val downloads: StateFlow<List<DownloadItem>> = container.db.dao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery
    private val _downloadFilter = MutableStateFlow(DownloadFilter.ALL)
    val downloadFilter: StateFlow<DownloadFilter> = _downloadFilter
    val filteredDownloads: StateFlow<List<DownloadItem>> =
        combine(downloads, searchQuery, downloadFilter) { items, query, filter ->
            items.filterDownloads(query, filter)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Live bytes/second per running download id. */
    val speeds: StateFlow<Map<Long, Long>> get() = engine.speeds

    /** Tree Uri of the chosen download folder, or null for the default location. */
    val downloadFolder: StateFlow<String?> get() = container.settings.downloadTreeUri

    val theme: StateFlow<AppTheme> get() = container.settings.theme

    /** Whether downloads interrupted by a previous run resume automatically on app start. */
    val autoResume: StateFlow<Boolean> get() = container.settings.autoResume
    val segmentedDownloads: StateFlow<Boolean> get() = container.settings.segmentedDownloads
    val maxParallelDownloads: StateFlow<Int> get() = container.settings.maxParallelDownloads
    val segmentConnections: StateFlow<Int> get() = container.settings.segmentConnections
    val wifiOnly: StateFlow<Boolean> get() = container.settings.wifiOnly
    val speedLimitBps: StateFlow<Long> get() = container.settings.speedLimitBps

    val adBlockEnabled: StateFlow<Boolean> get() = container.settings.adBlockEnabled
    val popupBlockingEnabled: StateFlow<Boolean> get() = container.settings.popupBlockingEnabled
    val sidebarActions: StateFlow<Set<String>> get() = container.settings.sidebarActions

    val bookmarks: StateFlow<List<Bookmark>> = container.db.bookmarkDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<HistoryEntry>> = container.db.historyDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setTheme(theme: AppTheme) = container.settings.setTheme(theme)

    fun setAutoResume(enabled: Boolean) = container.settings.setAutoResume(enabled)
    fun setSegmentedDownloads(enabled: Boolean) =
        container.settings.setSegmentedDownloads(enabled)
    fun setMaxParallelDownloads(count: Int) = container.settings.setMaxParallelDownloads(count)
    fun setSegmentConnections(count: Int) = container.settings.setSegmentConnections(count)
    fun setWifiOnly(enabled: Boolean) = container.settings.setWifiOnly(enabled)
    fun setSpeedLimitBps(bytesPerSecond: Long) =
        container.settings.setSpeedLimitBps(bytesPerSecond)
    fun setAdBlockEnabled(enabled: Boolean) = container.settings.setAdBlockEnabled(enabled)
    fun setPopupBlockingEnabled(enabled: Boolean) =
        container.settings.setPopupBlockingEnabled(enabled)
    fun setSidebarAction(id: String, enabled: Boolean) =
        container.settings.setSidebarAction(id, enabled)
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }
    fun setDownloadFilter(filter: DownloadFilter) {
        _downloadFilter.value = filter
    }

    fun setDownloadFolder(uri: Uri) {
        val resolver = container.contentResolver
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(uri, flags) }
        releaseCurrentFolderGrant(except = uri.toString())
        container.settings.setDownloadTreeUri(uri.toString())
    }

    fun resetDownloadFolder() {
        releaseCurrentFolderGrant(except = null)
        container.settings.setDownloadTreeUri(null)
    }

    private fun releaseCurrentFolderGrant(except: String?) {
        val old = container.settings.downloadTreeUri.value ?: return
        if (old == except) return
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { container.contentResolver.releasePersistableUriPermission(Uri.parse(old), flags) }
    }

    fun add(
        url: String,
        name: String,
        headers: Map<String, String> = emptyMap(),
        scheduledAt: Long? = null
    ) {
        viewModelScope.launch { engine.enqueue(url, name, headers, scheduledAt) }
    }

    fun addBatch(urls: List<String>) {
        viewModelScope.launch { engine.enqueueBatch(urls) }
    }

    fun addBookmark(url: String, title: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val dao = container.db.bookmarkDao()
            if (dao.countForUrl(url) == 0) {
                dao.insert(Bookmark(title = title.ifBlank { url }, url = url))
            }
        }
    }

    fun removeBookmark(id: Long) {
        viewModelScope.launch { container.db.bookmarkDao().delete(id) }
    }

    fun recordHistory(url: String, title: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val dao = container.db.historyDao()
            dao.deleteUrl(url)
            dao.insert(HistoryEntry(title = title.ifBlank { url }, url = url))
            dao.trim()
        }
    }

    fun removeHistory(id: Long) {
        viewModelScope.launch { container.db.historyDao().delete(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { container.db.historyDao().clear() }
    }

    fun pause(id: Long) = engine.pause(id)
    fun resume(id: Long) = engine.start(id)
    fun startNow(id: Long) = engine.startNow(id)
    fun moveQueue(id: Long, direction: Int) {
        viewModelScope.launch { engine.moveQueue(id, direction) }
    }
    fun remove(id: Long) = engine.remove(id)
}
