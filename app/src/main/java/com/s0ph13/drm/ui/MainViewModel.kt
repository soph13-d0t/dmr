package com.s0ph13.drm.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.s0ph13.drm.App
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.DownloadItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app as App
    private val engine get() = container.engine

    val downloads: StateFlow<List<DownloadItem>> = container.db.dao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Live bytes/second per running download id. */
    val speeds: StateFlow<Map<Long, Long>> get() = engine.speeds

    /** Tree Uri of the chosen download folder, or null for the default location. */
    val downloadFolder: StateFlow<String?> get() = container.settings.downloadTreeUri

    val theme: StateFlow<AppTheme> get() = container.settings.theme

    /** Whether downloads interrupted by a previous run resume automatically on app start. */
    val autoResume: StateFlow<Boolean> get() = container.settings.autoResume

    fun setTheme(theme: AppTheme) = container.settings.setTheme(theme)

    fun setAutoResume(enabled: Boolean) = container.settings.setAutoResume(enabled)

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

    fun add(url: String, name: String) {
        viewModelScope.launch { engine.enqueue(url, name) }
    }

    fun pause(id: Long) = engine.pause(id)
    fun resume(id: Long) = engine.start(id)
    fun remove(id: Long) = engine.remove(id)
}
