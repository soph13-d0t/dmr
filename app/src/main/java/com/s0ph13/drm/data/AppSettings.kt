package com.s0ph13.drm.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

val PARALLEL_DOWNLOADS_RANGE = 1..32
val SEGMENT_CONNECTIONS_RANGE = 1..16
val LOW_BATTERY_PERCENT_RANGE = 5..50
val MIN_FREE_STORAGE_MB_RANGE = 50..5000

const val DEFAULT_AD_BLOCK_LIST_URL =
    "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"

/**
 * Catalogue of UI themes. Most values map to a fixed
 * [androidx.compose.material3.ColorScheme] in the UI layer; [SYSTEM] follows the device
 * light/dark setting, [DYNAMIC] uses wallpaper colors on Android 12+, and [AMOLED] uses pure
 * black.
 */
enum class AppTheme { SYSTEM, LIGHT, DARK, AMOLED, OCEAN, FOREST, SUNSET, DYNAMIC }

/** Actions that can be shown in the browser's quick-access rail. */
enum class BrowserSidebarAction(val id: String, val label: String) {
    BACK("back", "Back"),
    FORWARD("forward", "Forward"),
    RELOAD("reload", "Reload / stop"),
    HOME("home", "Home"),
    NEW_TAB("new_tab", "New tab"),
    TABS("tabs", "Tabs"),
    FIND("find", "Find in page"),
    BOOKMARKS("bookmarks", "Bookmarks"),
    ADD_BOOKMARK("add_bookmark", "Bookmark page"),
    HISTORY("history", "History"),
    DESKTOP("desktop", "Desktop site"),
    USER_AGENT("user_agent", "User agent"),
    AUTO_REFRESH("auto_refresh", "Auto refresh"),
    DOWNLOAD_ALL("download_all", "Download all links"),
    MEDIA("media", "Page media"),
    COPY("copy", "Copy URL"),
    PASTE_GO("paste_go", "Paste and go"),
    VIEW_SOURCE("view_source", "View source"),
    SAVE_PAGE("save_page", "Save page"),
    SHARE("share", "Share page"),
    EXTERNAL("external", "Open external"),
    DOWNLOADS("downloads", "Downloads")
}

val DEFAULT_BROWSER_SIDEBAR_ACTIONS: Set<String> =
    BrowserSidebarAction.entries
        .filterNot {
            it == BrowserSidebarAction.AUTO_REFRESH || it == BrowserSidebarAction.USER_AGENT
        }
        .map { it.id }
        .toSet()

/** How the browser identifies itself to sites. */
enum class UserAgentMode(val label: String) {
    MOBILE("Mobile"),
    DESKTOP("Desktop"),
    CUSTOM("Custom")
}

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
    private val _maxParallelDownloads = MutableStateFlow(
        prefs.getInt(KEY_MAX_PARALLEL, 3).coerceIn(PARALLEL_DOWNLOADS_RANGE)
    )
    private val _segmentConnections = MutableStateFlow(
        prefs.getInt(KEY_SEGMENT_CONNECTIONS, 4).coerceIn(SEGMENT_CONNECTIONS_RANGE)
    )
    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, false))
    private val _pauseOnLowBattery = MutableStateFlow(prefs.getBoolean(KEY_PAUSE_LOW_BATTERY, false))
    private val _lowBatteryPercent = MutableStateFlow(
        prefs.getInt(KEY_LOW_BATTERY_PERCENT, 15).coerceIn(LOW_BATTERY_PERCENT_RANGE)
    )
    private val _pauseOnLowStorage = MutableStateFlow(prefs.getBoolean(KEY_PAUSE_LOW_STORAGE, false))
    private val _minFreeStorageMb = MutableStateFlow(
        prefs.getInt(KEY_MIN_FREE_STORAGE_MB, 200).coerceIn(MIN_FREE_STORAGE_MB_RANGE)
    )
    private val _speedLimitBps =
        MutableStateFlow(prefs.getLong(KEY_SPEED_LIMIT, 0L).coerceAtLeast(0L))
    private val _smartDownloadEnabled =
        MutableStateFlow(prefs.getBoolean(KEY_SMART_DOWNLOAD, false))
    private val _adBlockEnabled = MutableStateFlow(prefs.getBoolean(KEY_AD_BLOCK, true))
    private val _adBlockListUrl = MutableStateFlow(
        prefs.getString(KEY_AD_BLOCK_LIST_URL, DEFAULT_AD_BLOCK_LIST_URL) ?: DEFAULT_AD_BLOCK_LIST_URL
    )
    private val _adBlockLastUpdate = MutableStateFlow(prefs.getLong(KEY_AD_BLOCK_LAST_UPDATE, 0L))
    private val _popupBlockingEnabled = MutableStateFlow(prefs.getBoolean(KEY_POPUP_BLOCKING, true))
    private val _pasteGoBackground =
        MutableStateFlow(prefs.getBoolean(KEY_PASTE_GO_BACKGROUND, false))
    private val _sidebarActions = MutableStateFlow(readSidebarActions())
    private val _uaMode = MutableStateFlow(readUaMode())
    private val _customUserAgent = MutableStateFlow(prefs.getString(KEY_CUSTOM_UA, "").orEmpty())

    val downloadTreeUri: StateFlow<String?> = _downloadTreeUri.asStateFlow()
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    /** Resume downloads that were running when the app was last closed. */
    val autoResume: StateFlow<Boolean> = _autoResume.asStateFlow()

    /** Use parallel HTTP range requests for fresh downloads when the server supports them. */
    val segmentedDownloads: StateFlow<Boolean> = _segmentedDownloads.asStateFlow()

    /** Maximum number of downloads that may run at the same time. */
    val maxParallelDownloads: StateFlow<Int> = _maxParallelDownloads.asStateFlow()

    /** Number of range connections used for a single segmented download. */
    val segmentConnections: StateFlow<Int> = _segmentConnections.asStateFlow()

    /** Only start downloads while connected to Wi-Fi or Ethernet. */
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    /** Wait for charging or a battery level above [lowBatteryPercent]. */
    val pauseOnLowBattery: StateFlow<Boolean> = _pauseOnLowBattery.asStateFlow()
    val lowBatteryPercent: StateFlow<Int> = _lowBatteryPercent.asStateFlow()

    /** Wait for enough free space in the download directory. */
    val pauseOnLowStorage: StateFlow<Boolean> = _pauseOnLowStorage.asStateFlow()
    val minFreeStorageMb: StateFlow<Int> = _minFreeStorageMb.asStateFlow()

    /** Global download cap in bytes/second; 0 means unlimited. */
    val speedLimitBps: StateFlow<Long> = _speedLimitBps.asStateFlow()

    /** Offer to download a copied link when the app comes to the foreground. */
    val smartDownloadEnabled: StateFlow<Boolean> = _smartDownloadEnabled.asStateFlow()

    /** Block requests to known ad and tracker hosts in the browser. */
    val adBlockEnabled: StateFlow<Boolean> = _adBlockEnabled.asStateFlow()

    /** URL of the hosts/domain list used for ad blocking. */
    val adBlockListUrl: StateFlow<String> = _adBlockListUrl.asStateFlow()

    /** Epoch millis of the last successful filter-list update; 0 means never. */
    val adBlockLastUpdate: StateFlow<Long> = _adBlockLastUpdate.asStateFlow()

    /** Block popup windows that were not opened by a user gesture. */
    val popupBlockingEnabled: StateFlow<Boolean> = _popupBlockingEnabled.asStateFlow()

    /** Open paste-and-go links in a new tab without switching to it. */
    val pasteGoBackground: StateFlow<Boolean> = _pasteGoBackground.asStateFlow()

    /** IDs of the actions shown in the browser quick-access rail. */
    val sidebarActions: StateFlow<Set<String>> = _sidebarActions.asStateFlow()

    /** User-agent identity used by the browser. */
    val uaMode: StateFlow<UserAgentMode> = _uaMode.asStateFlow()

    /** Custom user-agent string used when [uaMode] is [UserAgentMode.CUSTOM]. */
    val customUserAgent: StateFlow<String> = _customUserAgent.asStateFlow()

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

    fun setMaxParallelDownloads(count: Int) {
        val value = count.coerceIn(PARALLEL_DOWNLOADS_RANGE)
        prefs.edit().putInt(KEY_MAX_PARALLEL, value).apply()
        _maxParallelDownloads.value = value
    }

    fun setSegmentConnections(count: Int) {
        val value = count.coerceIn(SEGMENT_CONNECTIONS_RANGE)
        prefs.edit().putInt(KEY_SEGMENT_CONNECTIONS, value).apply()
        _segmentConnections.value = value
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _wifiOnly.value = enabled
    }

    fun setPauseOnLowBattery(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAUSE_LOW_BATTERY, enabled).apply()
        _pauseOnLowBattery.value = enabled
    }

    fun setLowBatteryPercent(percent: Int) {
        val value = percent.coerceIn(LOW_BATTERY_PERCENT_RANGE)
        prefs.edit().putInt(KEY_LOW_BATTERY_PERCENT, value).apply()
        _lowBatteryPercent.value = value
    }

    fun setPauseOnLowStorage(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAUSE_LOW_STORAGE, enabled).apply()
        _pauseOnLowStorage.value = enabled
    }

    fun setMinFreeStorageMb(megabytes: Int) {
        val value = megabytes.coerceIn(MIN_FREE_STORAGE_MB_RANGE)
        prefs.edit().putInt(KEY_MIN_FREE_STORAGE_MB, value).apply()
        _minFreeStorageMb.value = value
    }

    fun setSpeedLimitBps(bytesPerSecond: Long) {
        val value = bytesPerSecond.coerceAtLeast(0L)
        prefs.edit().putLong(KEY_SPEED_LIMIT, value).apply()
        _speedLimitBps.value = value
    }

    fun setSmartDownloadEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_DOWNLOAD, enabled).apply()
        _smartDownloadEnabled.value = enabled
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AD_BLOCK, enabled).apply()
        _adBlockEnabled.value = enabled
    }

    fun setAdBlockListUrl(url: String) {
        val value = url.trim()
        prefs.edit().putString(KEY_AD_BLOCK_LIST_URL, value).apply()
        _adBlockListUrl.value = value
    }

    fun setAdBlockLastUpdate(timestamp: Long) {
        prefs.edit().putLong(KEY_AD_BLOCK_LAST_UPDATE, timestamp).apply()
        _adBlockLastUpdate.value = timestamp
    }

    fun setPopupBlockingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POPUP_BLOCKING, enabled).apply()
        _popupBlockingEnabled.value = enabled
    }

    fun setPasteGoBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PASTE_GO_BACKGROUND, enabled).apply()
        _pasteGoBackground.value = enabled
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

    fun setUaMode(mode: UserAgentMode) {
        prefs.edit().putString(KEY_UA_MODE, mode.name).apply()
        _uaMode.value = mode
    }

    fun setCustomUserAgent(value: String) {
        val trimmed = value.trim()
        prefs.edit().putString(KEY_CUSTOM_UA, trimmed).apply()
        _customUserAgent.value = trimmed
    }

    private fun readTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, null) ?: return AppTheme.SYSTEM
        return AppTheme.entries.firstOrNull { it.name == name } ?: AppTheme.SYSTEM
    }

    private fun readUaMode(): UserAgentMode {
        val name = prefs.getString(KEY_UA_MODE, null) ?: return UserAgentMode.MOBILE
        return UserAgentMode.entries.firstOrNull { it.name == name } ?: UserAgentMode.MOBILE
    }

    private fun readSidebarActions(): Set<String> =
        prefs.getStringSet(KEY_SIDEBAR_ACTIONS, null)?.toSet()
            ?: DEFAULT_BROWSER_SIDEBAR_ACTIONS

    private companion object {
        const val KEY_TREE_URI = "download_tree_uri"
        const val KEY_THEME = "theme"
        const val KEY_AUTO_RESUME = "auto_resume"
        const val KEY_SEGMENTED_DOWNLOADS = "segmented_downloads"
        const val KEY_MAX_PARALLEL = "max_parallel_downloads"
        const val KEY_SEGMENT_CONNECTIONS = "segment_connections"
        const val KEY_WIFI_ONLY = "wifi_only"
        const val KEY_PAUSE_LOW_BATTERY = "pause_on_low_battery"
        const val KEY_LOW_BATTERY_PERCENT = "low_battery_percent"
        const val KEY_PAUSE_LOW_STORAGE = "pause_on_low_storage"
        const val KEY_MIN_FREE_STORAGE_MB = "min_free_storage_mb"
        const val KEY_SPEED_LIMIT = "speed_limit_bps"
        const val KEY_SMART_DOWNLOAD = "smart_download"
        const val KEY_AD_BLOCK = "browser_ad_block"
        const val KEY_AD_BLOCK_LIST_URL = "browser_ad_block_list_url"
        const val KEY_AD_BLOCK_LAST_UPDATE = "browser_ad_block_last_update"
        const val KEY_POPUP_BLOCKING = "browser_popup_blocking"
        const val KEY_PASTE_GO_BACKGROUND = "paste_go_background"
        const val KEY_SIDEBAR_ACTIONS = "browser_sidebar_actions"
        const val KEY_UA_MODE = "browser_user_agent_mode"
        const val KEY_CUSTOM_UA = "browser_custom_user_agent"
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
