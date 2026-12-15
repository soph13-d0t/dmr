package com.s0ph13.drm.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** UI theme. [AMOLED] uses a pure black background for OLED panels. */
enum class AppTheme { SYSTEM, LIGHT, AMOLED }

/** Actions that can be shown in the browser's quick-access rail. */
enum class BrowserSidebarAction(val id: String, val label: String) {
    BACK("back", "Back"),
    FORWARD("forward", "Forward"),
    RELOAD("reload", "Reload / stop"),
    HOME("home", "Home"),
    FIND("find", "Find in page"),
    DESKTOP("desktop", "Desktop site"),
    DOWNLOAD_ALL("download_all", "Download all links"),
    COPY("copy", "Copy URL"),
    SHARE("share", "Share page"),
    EXTERNAL("external", "Open external"),
    DOWNLOADS("downloads", "Downloads")
}

val DEFAULT_BROWSER_SIDEBAR_ACTIONS: Set<String> =
    BrowserSidebarAction.entries.map { it.id }.toSet()

/**
 * User preferences: the download folder (a Storage Access Framework tree Uri,
 * `content://.../tree/...`, where `null` means the default location), the UI theme,
 * and whether to resume interrupted downloads when the app starts.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _downloadTreeUri = MutableStateFlow(prefs.getString(KEY_TREE_URI, null))
    private val _theme = MutableStateFlow(readTheme())
    private val _autoResume = MutableStateFlow(prefs.getBoolean(KEY_AUTO_RESUME, true))
    private val _segmentedDownloads =
        MutableStateFlow(prefs.getBoolean(KEY_SEGMENTED_DOWNLOADS, true))
    private val _adBlockEnabled = MutableStateFlow(prefs.getBoolean(KEY_AD_BLOCK, true))
    private val _popupBlockingEnabled = MutableStateFlow(prefs.getBoolean(KEY_POPUP_BLOCKING, true))
    private val _sidebarActions = MutableStateFlow(readSidebarActions())

    val downloadTreeUri: StateFlow<String?> = _downloadTreeUri.asStateFlow()
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    /** Resume downloads that were running when the app was last closed. */
    val autoResume: StateFlow<Boolean> = _autoResume.asStateFlow()

    /** Use parallel HTTP range requests for fresh downloads when the server supports them. */
    val segmentedDownloads: StateFlow<Boolean> = _segmentedDownloads.asStateFlow()

    /** Block requests to known ad and tracker hosts in the browser. */
    val adBlockEnabled: StateFlow<Boolean> = _adBlockEnabled.asStateFlow()

    /** Block popup windows that were not opened by a user gesture. */
    val popupBlockingEnabled: StateFlow<Boolean> = _popupBlockingEnabled.asStateFlow()

    /** IDs of the actions shown in the browser quick-access rail. */
    val sidebarActions: StateFlow<Set<String>> = _sidebarActions.asStateFlow()

    fun setDownloadTreeUri(uri: String?) {
        prefs.edit().apply {
            if (uri == null) remove(KEY_TREE_URI) else putString(KEY_TREE_URI, uri)
        }.apply()
        _downloadTreeUri.value = uri
    }

    fun setTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _theme.value = theme
    }

    fun setAutoResume(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RESUME, enabled).apply()
        _autoResume.value = enabled
    }

    fun setSegmentedDownloads(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEGMENTED_DOWNLOADS, enabled).apply()
        _segmentedDownloads.value = enabled
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AD_BLOCK, enabled).apply()
        _adBlockEnabled.value = enabled
    }

    fun setPopupBlockingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POPUP_BLOCKING, enabled).apply()
        _popupBlockingEnabled.value = enabled
    }

    fun setSidebarAction(id: String, enabled: Boolean) {
        setSidebarActions(
            _sidebarActions.value.toMutableSet().apply {
                if (enabled) add(id) else remove(id)
            }
        )
    }

    fun setSidebarActions(actions: Set<String>) {
        val copy = actions.toSet()
        prefs.edit().putStringSet(KEY_SIDEBAR_ACTIONS, copy).apply()
        _sidebarActions.value = copy
    }

    private fun readTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, null) ?: return AppTheme.SYSTEM
        return AppTheme.entries.firstOrNull { it.name == name } ?: AppTheme.SYSTEM
    }

    private fun readSidebarActions(): Set<String> =
        prefs.getStringSet(KEY_SIDEBAR_ACTIONS, null)?.toSet()
            ?: DEFAULT_BROWSER_SIDEBAR_ACTIONS

    private companion object {
        const val KEY_TREE_URI = "download_tree_uri"
        const val KEY_THEME = "theme"
        const val KEY_AUTO_RESUME = "auto_resume"
        const val KEY_SEGMENTED_DOWNLOADS = "segmented_downloads"
        const val KEY_AD_BLOCK = "browser_ad_block"
        const val KEY_POPUP_BLOCKING = "browser_popup_blocking"
        const val KEY_SIDEBAR_ACTIONS = "browser_sidebar_actions"
    }
}

/** True if we still hold a persisted write grant for [tree] (the user can revoke it in system settings). */
fun hasWriteAccess(context: Context, tree: Uri): Boolean =
    context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }

/** Human-readable form of a tree Uri, e.g. "Internal storage/Download/Movies". */
fun describeFolder(treeUri: String): String {
    val id = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUri)) }.getOrNull()
        ?: return treeUri
    val volume = id.substringBefore(':')
    val path = id.substringAfter(':', "")
    val root = if (volume == "primary") "Internal storage" else volume
    return if (path.isEmpty()) root else "$root/$path"
}
