package com.s0ph13.drm.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.room.withTransaction
import androidx.lifecycle.viewModelScope
import com.s0ph13.drm.App
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.Bookmark
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.browser.AdBlockList
import com.s0ph13.drm.data.HistoryEntry
import com.s0ph13.drm.data.SiteCredential
import com.s0ph13.drm.data.Status
import com.s0ph13.drm.data.decrypted
import com.s0ph13.drm.data.encrypted
import com.s0ph13.drm.data.UserAgentMode
import com.s0ph13.drm.data.UserScript
import com.s0ph13.drm.download.originKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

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
    val pauseOnLowBattery: StateFlow<Boolean> get() = container.settings.pauseOnLowBattery
    val lowBatteryPercent: StateFlow<Int> get() = container.settings.lowBatteryPercent
    val pauseOnLowStorage: StateFlow<Boolean> get() = container.settings.pauseOnLowStorage
    val minFreeStorageMb: StateFlow<Int> get() = container.settings.minFreeStorageMb
    val speedLimitBps: StateFlow<Long> get() = container.settings.speedLimitBps
    val smartDownloadEnabled: StateFlow<Boolean> get() = container.settings.smartDownloadEnabled

    val adBlockEnabled: StateFlow<Boolean> get() = container.settings.adBlockEnabled
    val adBlockListUrl: StateFlow<String> get() = container.settings.adBlockListUrl
    val adBlockLastUpdate: StateFlow<Long> get() = container.settings.adBlockLastUpdate
    val popupBlockingEnabled: StateFlow<Boolean> get() = container.settings.popupBlockingEnabled
    val pasteGoBackground: StateFlow<Boolean> get() = container.settings.pasteGoBackground
    val sidebarActions: StateFlow<Set<String>> get() = container.settings.sidebarActions
    val uaMode: StateFlow<UserAgentMode> get() = container.settings.uaMode
    val customUserAgent: StateFlow<String> get() = container.settings.customUserAgent

    val userScripts: StateFlow<List<UserScript>> = container.db.userScriptDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val siteCredentials: StateFlow<List<SiteCredential>> =
        container.db.siteCredentialDao().observeAll()
            .map { credentials -> credentials.map { it.decrypted(container.secretCipher) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
    fun setPauseOnLowBattery(enabled: Boolean) =
        container.settings.setPauseOnLowBattery(enabled)
    fun setLowBatteryPercent(percent: Int) = container.settings.setLowBatteryPercent(percent)
    fun setPauseOnLowStorage(enabled: Boolean) =
        container.settings.setPauseOnLowStorage(enabled)
    fun setMinFreeStorageMb(megabytes: Int) = container.settings.setMinFreeStorageMb(megabytes)
    fun setSpeedLimitBps(bytesPerSecond: Long) =
        container.settings.setSpeedLimitBps(bytesPerSecond)
    fun setSmartDownloadEnabled(enabled: Boolean) =
        container.settings.setSmartDownloadEnabled(enabled)
    fun setAdBlockEnabled(enabled: Boolean) = container.settings.setAdBlockEnabled(enabled)
    fun setAdBlockListUrl(url: String) = container.settings.setAdBlockListUrl(url)
    fun setPopupBlockingEnabled(enabled: Boolean) =
        container.settings.setPopupBlockingEnabled(enabled)
    fun setPasteGoBackground(enabled: Boolean) =
        container.settings.setPasteGoBackground(enabled)
    fun setSidebarAction(id: String, enabled: Boolean) =
        container.settings.setSidebarAction(id, enabled)
    fun setUaMode(mode: UserAgentMode) = container.settings.setUaMode(mode)
    fun setCustomUserAgent(value: String) = container.settings.setCustomUserAgent(value)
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
        scheduledAt: Long? = null,
        contentType: String? = null,
        speedLimitBps: Long? = null,
        segmentConnections: Int? = null,
        username: String? = null,
        password: String? = null
    ) {
        viewModelScope.launch {
            val origin = url.trim().toHttpUrlOrNull()
                ?.takeIf { it.scheme.equals("https", ignoreCase = true) }
                ?.originKey()
            val user = username?.trim().orEmpty()
            if (origin != null && (user.isNotEmpty() || !password.isNullOrEmpty())) {
                container.db.siteCredentialDao().upsert(
                    SiteCredential(origin, user, password.orEmpty())
                        .encrypted(container.secretCipher)
                )
            }
            engine.enqueue(
                url = url,
                requestedName = name,
                headers = headers,
                scheduledAt = scheduledAt,
                contentType = contentType,
                speedLimitBps = speedLimitBps,
                segmentConnections = segmentConnections
            )
        }
    }

    suspend fun updateAdBlockList(): Result<Int> = runCatching {
        withContext(Dispatchers.IO) {
            val url = container.settings.adBlockListUrl.value.trim()
            require(url.startsWith("http://") || url.startsWith("https://")) {
                "Enter an http(s) filter-list URL"
            }
            val request = Request.Builder().url(url).build()
            val text = engine.httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string() ?: error("Empty filter list")
            }
            val count = AdBlockList(container).save(text)
            check(count > 0) { "No hosts found in the filter list" }
            container.settings.setAdBlockLastUpdate(System.currentTimeMillis())
            count
        }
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

    fun saveUserScript(script: UserScript) {
        viewModelScope.launch {
            val dao = container.db.userScriptDao()
            if (script.id == 0L) dao.insert(script) else dao.update(script)
        }
    }

    fun deleteUserScript(id: Long) {
        viewModelScope.launch { container.db.userScriptDao().deleteById(id) }
    }

    fun saveSiteCredential(originalOrigin: String?, credential: SiteCredential) {
        viewModelScope.launch {
            container.db.withTransaction {
                val dao = container.db.siteCredentialDao()
                val stored = credential.encrypted(container.secretCipher)
                if (originalOrigin != null && originalOrigin != stored.origin) {
                    dao.delete(originalOrigin)
                }
                dao.upsert(stored)
            }
        }
    }

    fun deleteSiteCredential(origin: String) {
        viewModelScope.launch { container.db.siteCredentialDao().delete(origin) }
    }

    fun updateLimits(id: Long, speedLimitBps: Long?, segmentConnections: Int?) {
        viewModelScope.launch {
            container.db.dao().updateLimits(id, speedLimitBps, segmentConnections)
        }
    }

    fun pause(id: Long) = engine.pause(id)
    fun resume(id: Long) = engine.start(id)
    fun startNow(id: Long) = engine.startNow(id)
    fun moveQueue(id: Long, direction: Int) {
        viewModelScope.launch { engine.moveQueue(id, direction) }
    }
    fun remove(id: Long) = engine.remove(id)
}
