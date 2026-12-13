package com.s0ph13.drm.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** UI theme. [AMOLED] uses a pure black background for OLED panels. */
enum class AppTheme { SYSTEM, LIGHT, AMOLED }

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

    val downloadTreeUri: StateFlow<String?> = _downloadTreeUri.asStateFlow()
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    /** Resume downloads that were running when the app was last closed. */
    val autoResume: StateFlow<Boolean> = _autoResume.asStateFlow()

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

    private fun readTheme(): AppTheme {
        val name = prefs.getString(KEY_THEME, null) ?: return AppTheme.SYSTEM
        return AppTheme.entries.firstOrNull { it.name == name } ?: AppTheme.SYSTEM
    }

    private companion object {
        const val KEY_TREE_URI = "download_tree_uri"
        const val KEY_THEME = "theme"
        const val KEY_AUTO_RESUME = "auto_resume"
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
