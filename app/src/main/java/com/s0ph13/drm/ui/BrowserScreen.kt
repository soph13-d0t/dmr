@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.s0ph13.drm.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.browser.AdBlockList
import com.s0ph13.drm.browser.UserScriptMatcher
import com.s0ph13.drm.browser.extractors.ExtractorSupport
import com.s0ph13.drm.browser.extractors.SiteExtractorRegistry
import com.s0ph13.drm.data.Bookmark
import com.s0ph13.drm.data.BrowserSidebarAction
import com.s0ph13.drm.data.HistoryEntry
import com.s0ph13.drm.data.UserAgentMode
import com.s0ph13.drm.data.UserScript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.File

const val BROWSER_HOME_URL = "https://duckduckgo.com/"

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0.0.0 Safari/537.36"

private fun userAgentFor(
    mode: UserAgentMode,
    custom: String,
    default: String
): String = when (mode) {
    UserAgentMode.MOBILE -> default
    UserAgentMode.DESKTOP -> DESKTOP_USER_AGENT
    UserAgentMode.CUSTOM -> custom.trim().ifBlank { default }
}

private const val MAX_MEDIA_ITEMS = 50
private const val MAX_GRABBER_ITEMS = 1000


private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif")
private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "flv", "ts", "m3u8", "mpd")
private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "ogg", "wav", "flac")
private val FILE_EXTENSIONS = setOf(
    "pdf", "zip", "rar", "7z", "apk", "doc", "docx", "xls", "xlsx",
    "ppt", "pptx", "txt", "csv", "epub", "css", "js", "json", "xml"
)

private const val PAGE_HTML_JS =
    "(function(){var h=document.documentElement?document.documentElement.outerHTML:'';" +
        "return h.slice(0,2000000);})()"

private const val GRABBER_JS = """
JSON.stringify((() => {
  const items = [];
  const abs = (u) => { try { return new URL(u, document.baseURI).href; } catch (e) { return null; } };
  const add = (u, kind) => { if (!u) return; const url = abs(u); if (url && /^https?:/i.test(url)) items.push({url, kind}); };
  document.querySelectorAll('a[href]').forEach(a => add(a.href, 'link'));
  document.querySelectorAll('img[src]').forEach(img => add(img.currentSrc || img.src, 'image'));
  document.querySelectorAll('img[srcset], picture source[srcset]').forEach(el => {
    (el.srcset || '').split(',').forEach(part => add(part.trim().split(/\s+/)[0], 'image'));
  });
  document.querySelectorAll('video[src], video source[src]').forEach(v => add(v.currentSrc || v.src, 'video'));
  document.querySelectorAll('video[poster]').forEach(v => add(v.poster, 'image'));
  document.querySelectorAll('audio[src], audio source[src]').forEach(a => add(a.currentSrc || a.src, 'audio'));
  document.querySelectorAll('link[href]').forEach(l => {
    const rel = (l.rel || '').toLowerCase();
    if (rel.includes('stylesheet') || rel.includes('icon') || rel.includes('preload')) add(l.href, 'file');
  });
  return items;
})())
"""

private val MEDIA_MIME_BY_EXTENSION = mapOf(
    "mp4" to "video/mp4",
    "webm" to "video/webm",
    "mkv" to "video/x-matroska",
    "mp3" to "audio/mpeg",
    "m3u8" to "application/vnd.apple.mpegurl",
    "ts" to "video/mp2t",
    "aac" to "audio/aac",
    "flv" to "video/x-flv",
    "mov" to "video/quicktime",
    "m4a" to "audio/mp4",
    "mpd" to "application/dash+xml"
)

private val MEDIA_MIME_MARKERS = listOf(
    "video/",
    "audio/",
    "application/vnd.apple.mpegurl",
    "application/x-mpegurl",
    "application/dash+xml"
)

data class MediaItem(val url: String, val mime: String)

private data class GrabberItem(val url: String, val kind: String)

private enum class GrabberFilter(val label: String, val kind: String?) {
    ALL("All", null),
    LINKS("Links", "link"),
    IMAGES("Images", "image"),
    VIDEO("Video", "video"),
    AUDIO("Audio", "audio"),
    FILES("Files", "file")
}

private class WebViewHolder {
    var view: WebView? = null
}

private data class LinkTarget(val url: String, val isImage: Boolean)

/** One browser tab. The live WebView is recreated from [savedState] when the tab is selected. */
class BrowserTab(val id: Int, startUrl: String, val incognito: Boolean = false) {
    var title by mutableStateOf(titleFor(startUrl))
    var url by mutableStateOf(startUrl)
    var savedState: Bundle? = null
    var pendingUrl: String? = null
    var closed: Boolean = false
    var crashed by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var progress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var pendingHttpDownload by mutableStateOf<String?>(null)
    var media by mutableStateOf<List<MediaItem>>(emptyList())
    var blockedCount by mutableIntStateOf(0)
    var autoRefreshSec by mutableIntStateOf(0)
    var generation by mutableIntStateOf(0)

    fun addMedia(item: MediaItem) {
        if (media.size >= MAX_MEDIA_ITEMS) return
        val key = ExtractorSupport.canonicalMediaKey(item.url)
        if (media.any { ExtractorSupport.canonicalMediaKey(it.url) == key }) return
        media = media + item
    }
}

/** The remembered tab set for the browser; lives above the browser screen. */
class BrowserTabs(initialUrl: String) {
    private var nextId = 1

    val tabs = mutableStateListOf(BrowserTab(nextId++, initialUrl))
    var activeId by mutableIntStateOf(tabs.first().id)
    var desktopMode by mutableStateOf(false)

    val active: BrowserTab
        get() = tabs.firstOrNull { it.id == activeId } ?: tabs.first()

    fun newTab(
        url: String = BROWSER_HOME_URL,
        incognito: Boolean = false,
        select: Boolean = true
    ): BrowserTab {
        val tab = BrowserTab(nextId++, url, incognito)
        tabs.add(tab)
        if (select) activeId = tab.id
        return tab
    }

    fun select(tab: BrowserTab) {
        activeId = tab.id
    }

    fun close(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        tab.closed = true
        if (tabs.size == 1) {
            val replacement = BrowserTab(nextId++, BROWSER_HOME_URL)
            tabs[0] = replacement
            activeId = replacement.id
            return
        }
        tabs.removeAt(index)
        if (activeId == tab.id) {
            activeId = tabs[(index - 1).coerceAtLeast(0)].id
        }
    }
}

/**
 * 1DM-style in-app browser: multiple tabs, media sniffing, long-press link actions,
 * bookmarks/history, find-in-page and desktop mode. Downloads are handed to [onDownload]
 * so the existing insecure-HTTP confirmation still applies.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    vm: MainViewModel,
    tabs: BrowserTabs,
    onUrlChange: (String) -> Unit,
    onDownload: (String, String?, Map<String, String>) -> Unit,
    onOpenBrowserSettings: () -> Unit,
    onBackAtRoot: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val adBlockList = remember { AdBlockList(context) }
    val currentOnUrlChange by rememberUpdatedState(onUrlChange)
    val currentOnDownload by rememberUpdatedState(onDownload)
    val currentOnBackAtRoot by rememberUpdatedState(onBackAtRoot)

    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val adBlockEnabled by vm.adBlockEnabled.collectAsStateWithLifecycle()
    val adBlockLastUpdate by vm.adBlockLastUpdate.collectAsStateWithLifecycle()
    val popupBlockingEnabled by vm.popupBlockingEnabled.collectAsStateWithLifecycle()
    val pasteGoBackground by vm.pasteGoBackground.collectAsStateWithLifecycle()
    val sidebarActions by vm.sidebarActions.collectAsStateWithLifecycle()
    val uaMode by vm.uaMode.collectAsStateWithLifecycle()
    val customUserAgent by vm.customUserAgent.collectAsStateWithLifecycle()
    val userScripts by vm.userScripts.collectAsStateWithLifecycle()
    val currentAdBlock by rememberUpdatedState(adBlockEnabled)
    val currentPopupBlocking by rememberUpdatedState(popupBlockingEnabled)
    val currentUserScripts by rememberUpdatedState(userScripts)
    val active = tabs.active

    var input by rememberSaveable { mutableStateOf(active.url) }
    var addressFocused by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var linkTarget by remember { mutableStateOf<LinkTarget?>(null) }
    var showTabs by remember { mutableStateOf(false) }
    var showMedia by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by rememberSaveable { mutableStateOf("") }
    var showFindBar by rememberSaveable { mutableStateOf(false) }
    var sidebarVisible by rememberSaveable { mutableStateOf(true) }
    var desktopMode by rememberSaveable { mutableStateOf(tabs.desktopMode) }
    var showUserScripts by remember { mutableStateOf(false) }
    var showGrabber by remember { mutableStateOf(false) }
    var showUaDialog by remember { mutableStateOf(false) }
    var grabberItems by remember { mutableStateOf<List<GrabberItem>>(emptyList()) }
    var grabberSelected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var grabberFilter by remember { mutableStateOf(GrabberFilter.ALL) }
    var pendingBatchHttp by remember { mutableStateOf<List<String>>(emptyList()) }
    val browserView = remember { WebViewHolder() }

    LaunchedEffect(tabs.activeId) {
        input = tabs.active.url
        currentOnUrlChange(tabs.active.url)
        showMedia = false
        showFindBar = false
        showGrabber = false
        pendingBatchHttp = emptyList()
    }

    LaunchedEffect(tabs.desktopMode) {
        desktopMode = tabs.desktopMode
    }

    LaunchedEffect(adBlockLastUpdate) {
        adBlockList.reload()
    }

    LaunchedEffect(active.media.isEmpty()) {
        if (active.media.isEmpty()) showMedia = false
    }

    fun downloadHeaders(tab: BrowserTab): Map<String, String> = buildMap {
        val userAgent = browserView.view?.settings?.userAgentString
            ?: WebSettings.getDefaultUserAgent(context)
        userAgent.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
        tab.url.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?.let { put("Referer", it) }
    }

    fun requestDownload(tab: BrowserTab, url: String, mime: String? = null) {
        when (runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()) {
            "https" -> {
                currentOnDownload(url, mime, downloadHeaders(tab))
                Toast.makeText(context, "Added to downloads", Toast.LENGTH_SHORT).show()
            }
            "http" -> tab.pendingHttpDownload = url
            else -> Toast.makeText(
                context,
                "This download isn't supported",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun syncAddress(tab: BrowserTab, url: String) {
        tab.url = url
        if (tabs.activeId == tab.id) {
            currentOnUrlChange(url)
            if (!addressFocused) input = url
        }
    }

    fun openUrl(target: WebView?, url: String) {
        val uri = Uri.parse(url)
        if (isLoadableScheme(uri.scheme)) {
            target?.loadUrl(url)
        } else {
            openExternally(context, uri)?.let { fallback -> target?.loadUrl(fallback) }
        }
    }

    fun loadInActiveTab(url: String) {
        val tab = tabs.active
        val uri = Uri.parse(url)
        if (!isLoadableScheme(uri.scheme)) {
            openExternally(context, uri)
            return
        }
        tab.url = url
        tab.pendingUrl = url
        val view = browserView.view
        if (view != null && !tab.crashed) {
            view.loadUrl(url)
            tab.pendingUrl = null
        } else {
            tab.crashed = false
            tab.generation++
        }
        currentOnUrlChange(url)
    }

    fun navigate(raw: String) {
        val url = normalizeUrl(raw) ?: return
        input = url
        focusManager.clearFocus()
        loadInActiveTab(url)
    }

    fun newTab(
        raw: String = BROWSER_HOME_URL,
        incognito: Boolean = false,
        select: Boolean = true
    ): Boolean {
        val url = normalizeUrl(raw) ?: return false
        val uri = Uri.parse(url)
        if (!isLoadableScheme(uri.scheme)) {
            openExternally(context, uri)
            return false
        }
        tabs.newTab(url, incognito, select)
        showTabs = false
        showMedia = false
        return true
    }

    fun selectTab(tab: BrowserTab) {
        tabs.select(tab)
        showTabs = false
        showMedia = false
    }

    fun closeTab(tab: BrowserTab) {
        tabs.close(tab)
        showMedia = false
    }

    fun reload() {
        val view = browserView.view
        if (view == null) {
            tabs.active.pendingUrl = tabs.active.pendingUrl ?: tabs.active.url
            tabs.active.crashed = false
            tabs.active.generation++
        } else {
            view.reload()
        }
    }

    fun setDesktopMode(enabled: Boolean) {
        desktopMode = enabled
        tabs.desktopMode = enabled
        vm.setUaMode(if (enabled) UserAgentMode.DESKTOP else UserAgentMode.MOBILE)
    }

    fun toggleDesktopMode() = setDesktopMode(!desktopMode)

    fun addCurrentBookmark() {
        if (active.incognito) {
            Toast.makeText(context, "Bookmarks are off in incognito tabs", Toast.LENGTH_SHORT)
                .show()
            return
        }
        if (!isHttpUrl(active.url)) return
        vm.addBookmark(active.url, active.title)
        Toast.makeText(context, "Bookmark added", Toast.LENGTH_SHORT).show()
    }

    fun pasteAndGo() {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val text = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
        if (text.isNullOrBlank()) {
            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
        } else {
            val background = pasteGoBackground
            if (newTab(text, select = !background) && background) {
                Toast.makeText(context, "Opened in background", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun viewSource() {
        if (!isHttpUrl(active.url)) return
        newTab("view-source:${active.url}")
    }

    fun savePage() {
        val view = browserView.view
        if (view == null) {
            Toast.makeText(context, "Page isn't ready", Toast.LENGTH_SHORT).show()
            return
        }
        val safeTitle = active.title
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "page" }
            .take(60)
        val dir = File(context.filesDir, "saved_pages").apply { mkdirs() }
        val file = File(dir, "${safeTitle}_${System.currentTimeMillis()}.mht")
        view.saveWebArchive(file.absolutePath, false, object : ValueCallback<String> {
            override fun onReceiveValue(value: String?) {
                val message = if (value != null) {
                    "Saved ${file.name}"
                } else {
                    "Could not save page"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        })
    }

    fun cycleAutoRefresh() {
        active.autoRefreshSec = when (active.autoRefreshSec) {
            0 -> 15
            15 -> 30
            30 -> 60
            else -> 0
        }
        val message = if (active.autoRefreshSec == 0) {
            "Auto refresh off"
        } else {
            "Auto refresh every ${active.autoRefreshSec}s"
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(uaMode, customUserAgent) {
        desktopMode = uaMode == UserAgentMode.DESKTOP
        tabs.desktopMode = desktopMode
        browserView.view?.let { view ->
            val userAgent = userAgentFor(
                uaMode,
                customUserAgent,
                WebSettings.getDefaultUserAgent(context)
            )
            if (view.settings.userAgentString != userAgent) {
                view.settings.userAgentString = userAgent
                view.reload()
            }
        }
    }

    LaunchedEffect(active.id, active.autoRefreshSec) {
        val seconds = active.autoRefreshSec
        if (seconds > 0) {
            while (true) {
                delay(seconds * 1000L)
                reload()
            }
        }
    }

    fun toggleFindBar() {
        if (showFindBar) {
            showFindBar = false
            findQuery = ""
            browserView.view?.clearMatches()
        } else {
            showFind = false
            showFindBar = true
        }
    }

    fun collectPageResources() {
        val view = browserView.view
        if (view == null) {
            Toast.makeText(context, "Page isn't ready", Toast.LENGTH_SHORT).show()
            return
        }
        view.evaluateJavascript(GRABBER_JS) { result ->
            val items = parseGrabberItems(result)
            if (items.isEmpty()) {
                Toast.makeText(context, "No downloadable items found", Toast.LENGTH_SHORT).show()
            } else {
                grabberItems = items
                grabberSelected = items.mapTo(linkedSetOf()) { it.url }
                grabberFilter = GrabberFilter.ALL
                showGrabber = true
            }
        }
    }

    fun enqueueSelected(links: List<String>) {
        val httpLinks = mutableListOf<String>()
        var queued = 0
        links.forEach { url ->
            when (runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()) {
                "https" -> {
                    currentOnDownload(url, null, downloadHeaders(active))
                    queued++
                }
                "http" -> httpLinks += url
            }
        }
        if (queued > 0) {
            Toast.makeText(context, "Added $queued downloads", Toast.LENGTH_SHORT).show()
        }
        when {
            httpLinks.size == 1 -> active.pendingHttpDownload = httpLinks.first()
            httpLinks.isNotEmpty() -> pendingBatchHttp = httpLinks
        }
    }

    BackHandler {
        if (addressFocused) {
            focusManager.clearFocus()
            return@BackHandler
        }
        val view = browserView.view
        if (view != null && view.canGoBack()) view.goBack() else currentOnBackAtRoot()
    }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { browserView.view?.goBack() }, enabled = active.canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    IconButton(onClick = { browserView.view?.goForward() }, enabled = active.canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { addressFocused = it.isFocused },
                        placeholder = { Text("Search or enter address") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { navigate(input) }),
                        trailingIcon = {
                            if (active.loading) {
                                IconButton(onClick = { browserView.view?.stopLoading() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Stop")
                                }
                            } else {
                                IconButton(onClick = { reload() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reload")
                                }
                            }
                        }
                    )
                    IconButton(onClick = { showTabs = true }) {
                        BadgedBox(badge = { Badge { Text("${tabs.tabs.size}") } }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Tabs")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Home") },
                                onClick = {
                                    menuOpen = false
                                    navigate(BROWSER_HOME_URL)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New incognito tab") },
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    newTab(incognito = true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bookmarks") },
                                onClick = {
                                    menuOpen = false
                                    showBookmarks = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("History") },
                                onClick = {
                                    menuOpen = false
                                    showHistory = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Find in page") },
                                onClick = {
                                    menuOpen = false
                                    showFindBar = false
                                    browserView.view?.clearMatches()
                                    showFind = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Desktop site") },
                                leadingIcon = {
                                    if (desktopMode) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    menuOpen = false
                                    toggleDesktopMode()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Browser settings") },
                                leadingIcon = {
                                    Icon(Icons.Default.Settings, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    onOpenBrowserSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("User scripts") },
                                leadingIcon = {
                                    Icon(Icons.Default.Create, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    showUserScripts = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open in external browser") },
                                onClick = {
                                    menuOpen = false
                                    openInAnotherApp(context, tabs.active.url)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share link") },
                                onClick = {
                                    menuOpen = false
                                    shareLink(context, tabs.active.url)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy link") },
                                onClick = {
                                    menuOpen = false
                                    copyLink(context, tabs.active.url)
                                }
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (active.media.isNotEmpty()) {
                FloatingActionButton(onClick = { showMedia = true }) {
                    BadgedBox(badge = { Badge { Text("${active.media.size}") } }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Detected media")
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (active.incognito) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        "Incognito tab — history and bookmarks are off",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            if (showFindBar) {
                BrowserFindBar(
                    query = findQuery,
                    onQueryChange = {
                        findQuery = it
                        if (it.isBlank()) browserView.view?.clearMatches()
                        else browserView.view?.findAllAsync(it)
                    },
                    onNext = { browserView.view?.findNext(true) },
                    onPrevious = { browserView.view?.findNext(false) },
                    onClose = {
                        showFindBar = false
                        findQuery = ""
                        browserView.view?.clearMatches()
                    }
                )
            }
            if (active.loading) {
                LinearProgressIndicator(
                    progress = { active.progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (active.crashed) {
                BrowserCrashed(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onReload = { reload() },
                    onHome = {
                        active.pendingUrl = BROWSER_HOME_URL
                        active.crashed = false
                        active.generation++
                    }
                )
            } else {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        key(active.id, active.generation) {
                            val tab = active
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    val view = WebView(ctx)
                                    browserView.view = view
                                    view.settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        loadWithOverviewMode = true
                                        useWideViewPort = true
                                        builtInZoomControls = true
                                        displayZoomControls = false
                                        allowFileAccess = false
                                        allowContentAccess = false
                                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        mediaPlaybackRequiresUserGesture = true
                                        javaScriptCanOpenWindowsAutomatically = false
                                        setSupportMultipleWindows(true)
                                        userAgentString = userAgentFor(
                                            uaMode,
                                            customUserAgent,
                                            WebSettings.getDefaultUserAgent(ctx)
                                        )
                                    }

                                    view.webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                            tab.loading = true
                                            tab.progress = 0
                                            tab.media = emptyList()
                                            if (url != null) {
                                                detectMedia(url, emptyMap())?.let { mime ->
                                                    tab.addMedia(MediaItem(url, mime))
                                                }
                                            }
                                            updateNavigation(view, tab)
                                        }

                                        override fun onPageFinished(view: WebView, url: String?) {
                                            tab.loading = false
                                            tab.progress = 100
                                            updateNavigation(view, tab)
                                            if (url != null) {
                                                tab.title = view.title?.takeIf { it.isNotBlank() } ?: tab.title
                                                syncAddress(tab, url)
                                                if (isHttpUrl(url) && !tab.incognito) {
                                                    vm.recordHistory(url, tab.title)
                                                }
                                                if (isHttpUrl(url)) {
                                                    injectUserScripts(view, url, currentUserScripts)
                                                    val headers = downloadHeaders(tab)
                                                    view.evaluateJavascript(PAGE_HTML_JS) { result ->
                                                        val html = decodeJavascriptString(result)
                                                            ?: return@evaluateJavascript
                                                        scope.launch {
                                                            val found = withContext(Dispatchers.Default) {
                                                                SiteExtractorRegistry.extract(
                                                                    url,
                                                                    html,
                                                                    headers
                                                                )
                                                            }
                                                            if (tab.url == url) {
                                                                found.forEach { tab.addMedia(it) }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        override fun doUpdateVisitedHistory(
                                            view: WebView,
                                            url: String?,
                                            isReload: Boolean
                                        ) {
                                            updateNavigation(view, tab)
                                            if (url != null) syncAddress(tab, url)
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView,
                                            request: WebResourceRequest
                                        ): Boolean {
                                            val scheme = request.url.scheme?.lowercase()
                                            if (isLoadableScheme(scheme)) return false
                                            if (!request.isForMainFrame) return true
                                            openExternally(context, request.url)
                                                ?.let { fallback -> view.loadUrl(fallback) }
                                            return true
                                        }

                                        override fun onLoadResource(view: WebView, url: String) {
                                            detectMedia(url, emptyMap())?.let { mime ->
                                                view.post { tab.addMedia(MediaItem(url, mime)) }
                                            }
                                        }

                                        override fun shouldInterceptRequest(
                                            view: WebView,
                                            request: WebResourceRequest
                                        ): android.webkit.WebResourceResponse? {
                                            val url = request.url.toString()
                                            if (currentAdBlock &&
                                                !request.isForMainFrame &&
                                                adBlockList.isBlocked(request.url.host)
                                            ) {
                                                view.post { tab.blockedCount++ }
                                                return WebResourceResponse(
                                                    "text/plain",
                                                    "utf-8",
                                                    204,
                                                    "No Content",
                                                    emptyMap(),
                                                    ByteArrayInputStream(ByteArray(0))
                                                )
                                            }
                                            detectMedia(url, request.requestHeaders)?.let { mime ->
                                                view.post { tab.addMedia(MediaItem(url, mime)) }
                                            }
                                            return super.shouldInterceptRequest(view, request)
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView,
                                            detail: RenderProcessGoneDetail
                                        ): Boolean {
                                            if (browserView.view === view) browserView.view = null
                                            tab.pendingUrl = tab.url
                                            tab.savedState = null
                                            tab.loading = false
                                            tab.progress = 0
                                            tab.canGoBack = false
                                            tab.canGoForward = false
                                            tab.crashed = true
                                            tab.generation++
                                            Toast.makeText(
                                                context,
                                                "The browser stopped unexpectedly",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            return true
                                        }
                                    }

                                    view.webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                                            tab.progress = newProgress
                                            tab.loading = newProgress < 100
                                        }

                                        override fun onReceivedTitle(view: WebView, title: String?) {
                                            if (!title.isNullOrBlank()) tab.title = title
                                        }

                                        override fun onCreateWindow(
                                            view: WebView,
                                            isDialog: Boolean,
                                            isUserGesture: Boolean,
                                            resultMsg: Message
                                        ): Boolean {
                                            if (isDialog) return false
                                            if (currentPopupBlocking && !isUserGesture) {
                                                tab.blockedCount++
                                                return true // Swallow the request; no transport WebView.
                                            }
                                            val transport = resultMsg.obj as? WebView.WebViewTransport
                                                ?: return false
                                            val popup = WebView(view.context)
                                            popup.settings.javaScriptEnabled = true
                                            popup.settings.domStorageEnabled = true
                                            popup.settings.userAgentString = view.settings.userAgentString
                                            popup.webViewClient = object : WebViewClient() {
                                                override fun onPageStarted(
                                                    popupView: WebView,
                                                    url: String?,
                                                    favicon: Bitmap?
                                                ) {
                                                    if (url == null || url.startsWith("about:", true)) return
                                                    popupView.post { popupView.destroy() }
                                                    openUrl(view, url)
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    popupView: WebView,
                                                    request: WebResourceRequest
                                                ): Boolean {
                                                    if (!request.isForMainFrame) return false
                                                    val url = request.url.toString()
                                                    return when (request.url.scheme?.lowercase()) {
                                                        "http", "https", "blob" -> {
                                                            popupView.post { popupView.destroy() }
                                                            openUrl(view, url)
                                                            true
                                                        }
                                                        "about" -> false
                                                        else -> {
                                                            popupView.post { popupView.destroy() }
                                                            openExternally(context, request.url)
                                                                ?.let { fallback -> view.loadUrl(fallback) }
                                                            true
                                                        }
                                                    }
                                                }

                                                override fun onRenderProcessGone(
                                                    popupView: WebView,
                                                    detail: RenderProcessGoneDetail
                                                ): Boolean {
                                                    runCatching { popupView.destroy() }
                                                    return true
                                                }
                                            }
                                            transport.webView = popup
                                            resultMsg.sendToTarget()
                                            return true
                                        }

                                        override fun onCloseWindow(window: WebView) {
                                            runCatching { window.destroy() }
                                        }
                                    }

                                    view.setDownloadListener { url, _, _, _, _ -> requestDownload(tab, url) }

                                    view.setOnLongClickListener {
                                        val hit = view.hitTestResult
                                        val isImage = hit.type == WebView.HitTestResult.IMAGE_TYPE ||
                                            hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                                        val url = when (hit.type) {
                                            WebView.HitTestResult.SRC_ANCHOR_TYPE,
                                            WebView.HitTestResult.IMAGE_TYPE,
                                            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> hit.extra
                                            else -> null
                                        }
                                        if (url.isNullOrBlank()) {
                                            false
                                        } else {
                                            linkTarget = LinkTarget(url, isImage)
                                            true
                                        }
                                    }

                                    val pending = tab.pendingUrl
                                    val saved = tab.savedState
                                    tab.pendingUrl = null
                                    tab.savedState = null
                                    when {
                                        pending != null -> view.loadUrl(pending)
                                        saved != null -> {
                                            runCatching { view.restoreState(saved) }
                                            if (view.url == null) view.loadUrl(tab.url)
                                            updateNavigation(view, tab)
                                        }
                                        else -> view.loadUrl(tab.url)
                                    }
                                    view.onResume()
                                    view
                                },
                                onRelease = { view ->
                                    if (!tab.closed && !tab.crashed) {
                                        updateNavigation(view, tab)
                                        tab.loading = false
                                        if (!tab.incognito) {
                                            runCatching {
                                                tab.savedState = Bundle().also { view.saveState(it) }
                                            }
                                        }
                                    }
                                    if (browserView.view === view) browserView.view = null
                                    (view.parent as? ViewGroup)?.removeView(view)
                                    runCatching { view.destroy() }
                                }
                            )
                        }
                    }
                    BrowserSidebar(
                        visible = sidebarVisible,
                        onToggle = { sidebarVisible = !sidebarVisible },
                        visibleActions = sidebarActions,
                        onCustomize = onOpenBrowserSettings,
                        canGoBack = active.canGoBack,
                        canGoForward = active.canGoForward,
                        loading = active.loading,
                        onBack = { browserView.view?.goBack() },
                        onForward = { browserView.view?.goForward() },
                        onReloadOrStop = {
                            if (active.loading) browserView.view?.stopLoading() else reload()
                        },
                        onHome = { navigate(BROWSER_HOME_URL) },
                        onNewTab = { newTab() },
                        onTabs = { showTabs = true },
                        onFind = ::toggleFindBar,
                        onBookmarks = { showBookmarks = true },
                        onAddBookmark = ::addCurrentBookmark,
                        onHistory = { showHistory = true },
                        desktopMode = desktopMode,
                        onToggleDesktop = ::toggleDesktopMode,
                        onUserAgent = { showUaDialog = true },
                        autoRefreshSec = active.autoRefreshSec,
                        onAutoRefresh = ::cycleAutoRefresh,
                        onDownloadAll = ::collectPageResources,
                        onMedia = { showMedia = true },
                        mediaAvailable = active.media.isNotEmpty(),
                        onCopyUrl = { copyLink(context, input) },
                        onPasteGo = ::pasteAndGo,
                        onViewSource = ::viewSource,
                        onSavePage = ::savePage,
                        onShare = { shareLink(context, tabs.active.url) },
                        onOpenExternal = { openInAnotherApp(context, tabs.active.url) },
                        onDownloads = { currentOnBackAtRoot() }
                    )
                }
            }
        }
    }

    active.pendingHttpDownload?.let { url ->
        AlertDialog(
            onDismissRequest = { active.pendingHttpDownload = null },
            title = { Text("Insecure connection") },
            text = {
                Text(
                    "This URL uses unencrypted HTTP. The download can be intercepted " +
                        "or modified on the network. Continue anyway?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        active.pendingHttpDownload = null
                        currentOnDownload(url, null, downloadHeaders(active))
                        Toast.makeText(context, "Added to downloads", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { active.pendingHttpDownload = null }) { Text("Cancel") }
            }
        )
    }

    if (showGrabber) {
        val visibleItems = grabberItems.filter {
            grabberFilter.kind == null || it.kind == grabberFilter.kind
        }
        AlertDialog(
            onDismissRequest = { showGrabber = false },
            title = { Text("Website grabber") },
            text = {
                Column {
                    Text(
                        "${grabberItems.size} downloadable item(s) found",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    ) {
                        GrabberFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = grabberFilter == filter,
                                onClick = { grabberFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                    }
                    Row {
                        TextButton(
                            onClick = {
                                grabberSelected = grabberItems.mapTo(linkedSetOf()) { it.url }
                            }
                        ) { Text("Select all") }
                        TextButton(onClick = { grabberSelected = emptySet() }) {
                            Text("Clear")
                        }
                    }
                    if (visibleItems.isEmpty()) {
                        Text("No items in this filter")
                    } else {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                            items(visibleItems, key = { it.url }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                grabberSelected = if (item.url in grabberSelected) {
                                                    grabberSelected - item.url
                                                } else {
                                                    grabberSelected + item.url
                                                }
                                            }
                                        )
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.url in grabberSelected,
                                        onCheckedChange = { checked ->
                                            grabberSelected = if (checked) {
                                                grabberSelected + item.url
                                            } else {
                                                grabberSelected - item.url
                                            }
                                        }
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.url,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            item.kind.replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = grabberItems
                            .filter { it.url in grabberSelected }
                            .map { it.url }
                        showGrabber = false
                        enqueueSelected(selected)
                    },
                    enabled = grabberSelected.isNotEmpty()
                ) {
                    Text("Download selected")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGrabber = false }) { Text("Cancel") }
            }
        )
    }

    if (pendingBatchHttp.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingBatchHttp = emptyList() },
            title = { Text("Insecure connection") },
            text = {
                Text(
                    "${pendingBatchHttp.size} selected item(s) use unencrypted HTTP. " +
                        "The download can be intercepted or modified on the network. " +
                        "Continue anyway?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val links = pendingBatchHttp
                        pendingBatchHttp = emptyList()
                        links.forEach { currentOnDownload(it, null, downloadHeaders(tabs.active)) }
                        Toast.makeText(
                            context,
                            "Added ${links.size} downloads",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatchHttp = emptyList() }) { Text("Cancel") }
            }
        )
    }

    linkTarget?.let { target ->
        LinkDialog(
            target = target,
            onDownload = {
                linkTarget = null
                requestDownload(tabs.active, target.url)
            },
            onOpenInNewTab = {
                linkTarget = null
                newTab(target.url)
            },
            onCopy = {
                linkTarget = null
                copyLink(context, target.url)
            },
            onShare = {
                linkTarget = null
                shareLink(context, target.url)
            },
            onDismiss = { linkTarget = null }
        )
    }

    if (showMedia) {
        MediaSheet(
            media = active.media,
            onDownload = { item ->
                showMedia = false
                requestDownload(active, item.url, item.mime)
            },
            onDismiss = { showMedia = false }
        )
    }

    if (showTabs) {
        TabsSheet(
            tabs = tabs,
            onSelect = ::selectTab,
            onClose = ::closeTab,
            onNew = { newTab() },
            onNewIncognito = { newTab(incognito = true) },
            onDismiss = { showTabs = false }
        )
    }

    if (showBookmarks) {
        BookmarksSheet(
            bookmarks = bookmarks,
            canAddCurrent = !active.incognito,
            onOpen = { bookmark ->
                showBookmarks = false
                navigate(bookmark.url)
            },
            onDelete = { bookmark -> vm.removeBookmark(bookmark.id) },
            onAddCurrent = {
                when {
                    active.incognito -> Toast.makeText(
                        context,
                        "Bookmarks are off in incognito tabs",
                        Toast.LENGTH_SHORT
                    ).show()
                    isHttpUrl(active.url) -> {
                        vm.addBookmark(active.url, active.title)
                        Toast.makeText(context, "Bookmark added", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showBookmarks = false }
        )
    }

    if (showHistory) {
        HistorySheet(
            history = history,
            onOpen = { entry ->
                showHistory = false
                navigate(entry.url)
            },
            onDelete = { entry -> vm.removeHistory(entry.id) },
            onClear = { vm.clearHistory() },
            onDismiss = { showHistory = false }
        )
    }

    if (showUaDialog) {
        UserAgentDialog(
            mode = uaMode,
            customUserAgent = customUserAgent,
            onModeChange = vm::setUaMode,
            onCustomUserAgentChange = vm::setCustomUserAgent,
            onDismiss = { showUaDialog = false }
        )
    }

    if (showFind) {
        FindDialog(
            query = findQuery,
            onQueryChange = {
                findQuery = it
                if (it.isBlank()) browserView.view?.clearMatches()
                else browserView.view?.findAllAsync(it)
            },
            onNext = { browserView.view?.findNext(true) },
            onPrevious = { browserView.view?.findNext(false) },
            onDismiss = {
                showFind = false
                findQuery = ""
                browserView.view?.clearMatches()
            }
        )
    }

    if (showUserScripts) {
        UserScriptsDialog(
            scripts = userScripts,
            onSave = vm::saveUserScript,
            onDelete = vm::deleteUserScript,
            onDismiss = { showUserScripts = false }
        )
    }
}

@Composable
private fun BrowserFindBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Find in page") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() })
            )
            IconButton(onClick = onPrevious) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close find bar")
            }
        }
    }
}

@Composable
private fun UserScriptsDialog(
    scripts: List<UserScript>,
    onSave: (UserScript) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf<UserScript?>(null) }
    var adding by remember { mutableStateOf(false) }

    if (adding || editing != null) {
        UserScriptEditor(
            script = editing ?: UserScript(
                name = "",
                urlPattern = "*://*/*",
                code = ""
            ),
            onSave = {
                onSave(it)
                adding = false
                editing = null
            },
            onDismiss = {
                adding = false
                editing = null
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("User scripts") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Enabled scripts run after a matching page finishes loading.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (scripts.isEmpty()) {
                    Text(
                        "No user scripts yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
                scripts.forEach { script ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(script.name)
                            Text(
                                script.urlPattern,
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (!script.enabled) {
                                Text("Disabled", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = { editing = script }) {
                            Icon(Icons.Default.Create, contentDescription = "Edit script")
                        }
                        IconButton(onClick = { onDelete(script.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete script")
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { adding = true }) { Text("Add script") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun UserScriptEditor(
    script: UserScript,
    onSave: (UserScript) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(script.id) { mutableStateOf(script.name) }
    var pattern by remember(script.id) { mutableStateOf(script.urlPattern) }
    var code by remember(script.id) { mutableStateOf(script.code) }
    var enabled by remember(script.id) { mutableStateOf(script.enabled) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (script.id == 0L) "New user script" else "Edit user script") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("URL pattern") },
                    supportingText = { Text("Glob pattern, for example *://*.example.com/*") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("JavaScript") },
                    minLines = 6,
                    maxLines = 12
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && pattern.isNotBlank() && code.isNotBlank(),
                onClick = {
                    onSave(
                        script.copy(
                            name = name.trim(),
                            urlPattern = pattern.trim(),
                            code = code,
                            enabled = enabled
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BrowserSettingsScreen(
    vm: MainViewModel,
    blockedCount: Int,
    onBack: () -> Unit
) {
    val adBlockEnabled by vm.adBlockEnabled.collectAsStateWithLifecycle()
    val popupBlockingEnabled by vm.popupBlockingEnabled.collectAsStateWithLifecycle()
    val pasteGoBackground by vm.pasteGoBackground.collectAsStateWithLifecycle()
    val sidebarActions by vm.sidebarActions.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browser settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsSectionHeader("Privacy")
            SettingSwitchRow(
                title = "Ad blocking",
                subtitle = "Block known ad and tracker hosts",
                checked = adBlockEnabled,
                onCheckedChange = vm::setAdBlockEnabled
            )
            SettingSwitchRow(
                title = "Popup blocking",
                subtitle = "Block popups that were not opened by a tap",
                checked = popupBlockingEnabled,
                onCheckedChange = vm::setPopupBlockingEnabled
            )
            if (blockedCount > 0) {
                Text(
                    "Blocked on this tab: $blockedCount",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            SettingsSectionHeader("Tabs")
            SettingSwitchRow(
                title = "Open paste-and-go tabs in background",
                subtitle = "Paste and go opens a new tab without switching to it",
                checked = pasteGoBackground,
                onCheckedChange = vm::setPasteGoBackground
            )

            SettingsSectionHeader("Sidebar")
            Text("Quick actions", style = MaterialTheme.typography.titleSmall)
            BrowserSidebarAction.entries.forEach { action ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable {
                            vm.setSidebarAction(action.id, action.id !in sidebarActions)
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = action.id in sidebarActions,
                        onCheckedChange = { checked ->
                            vm.setSidebarAction(action.id, checked)
                        }
                    )
                    Text(action.label)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Column(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        HorizontalDivider(Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.labelSmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BrowserSidebar(
    visible: Boolean,
    onToggle: () -> Unit,
    visibleActions: Set<String>,
    onCustomize: () -> Unit,
    canGoBack: Boolean,
    canGoForward: Boolean,
    loading: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onNewTab: () -> Unit,
    onTabs: () -> Unit,
    onFind: () -> Unit,
    onBookmarks: () -> Unit,
    onAddBookmark: () -> Unit,
    onHistory: () -> Unit,
    desktopMode: Boolean,
    onToggleDesktop: () -> Unit,
    onUserAgent: () -> Unit,
    autoRefreshSec: Int,
    onAutoRefresh: () -> Unit,
    onDownloadAll: () -> Unit,
    onMedia: () -> Unit,
    mediaAvailable: Boolean,
    onCopyUrl: () -> Unit,
    onPasteGo: () -> Unit,
    onViewSource: () -> Unit,
    onSavePage: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onDownloads: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxHeight()
    ) {
        if (!visible) {
            Column(
                modifier = Modifier.width(24.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onToggle, modifier = Modifier.size(24.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Expand quick actions",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.width(40.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Collapse quick actions",
                        modifier = Modifier.size(20.dp)
                    )
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (BrowserSidebarAction.BACK.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            enabled = canGoBack,
                            onClick = onBack
                        )
                    }
                    if (BrowserSidebarAction.FORWARD.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward",
                            enabled = canGoForward,
                            onClick = onForward
                        )
                    }
                    if (BrowserSidebarAction.RELOAD.id in visibleActions) {
                        SidebarButton(
                            icon = if (loading) Icons.Default.Close else Icons.Default.Refresh,
                            contentDescription = if (loading) "Stop loading" else "Reload",
                            onClick = onReloadOrStop
                        )
                    }
                    if (BrowserSidebarAction.HOME.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Home,
                            contentDescription = "Home",
                            onClick = onHome
                        )
                    }
                    if (BrowserSidebarAction.NEW_TAB.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Add,
                            contentDescription = "New tab",
                            onClick = onNewTab
                        )
                    }
                    if (BrowserSidebarAction.TABS.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Tab,
                            contentDescription = "Tabs",
                            onClick = onTabs
                        )
                    }
                    if (BrowserSidebarAction.FIND.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Search,
                            contentDescription = "Find in page",
                            onClick = onFind
                        )
                    }
                    if (BrowserSidebarAction.BOOKMARKS.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Star,
                            contentDescription = "Bookmarks",
                            onClick = onBookmarks
                        )
                    }
                    if (BrowserSidebarAction.ADD_BOOKMARK.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.BookmarkAdd,
                            contentDescription = "Bookmark page",
                            onClick = onAddBookmark
                        )
                    }
                    if (BrowserSidebarAction.HISTORY.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.History,
                            contentDescription = "History",
                            onClick = onHistory
                        )
                    }
                    if (BrowserSidebarAction.DESKTOP.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.DesktopWindows,
                            contentDescription = "Desktop site",
                            active = desktopMode,
                            onClick = onToggleDesktop
                        )
                    }
                    if (BrowserSidebarAction.USER_AGENT.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Person,
                            contentDescription = "User agent",
                            onClick = onUserAgent
                        )
                    }
                    if (BrowserSidebarAction.AUTO_REFRESH.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Autorenew,
                            contentDescription = "Auto refresh",
                            active = autoRefreshSec > 0,
                            onClick = onAutoRefresh
                        )
                    }
                    if (BrowserSidebarAction.DOWNLOAD_ALL.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.DownloadForOffline,
                            contentDescription = "Website grabber",
                            onClick = onDownloadAll
                        )
                    }
                    if (BrowserSidebarAction.MEDIA.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Movie,
                            contentDescription = "Page media",
                            enabled = mediaAvailable,
                            onClick = onMedia
                        )
                    }
                    if (BrowserSidebarAction.COPY.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.ContentCopy,
                            contentDescription = "Copy URL",
                            onClick = onCopyUrl
                        )
                    }
                    if (BrowserSidebarAction.PASTE_GO.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.PlayArrow,
                            contentDescription = "Paste and go",
                            onClick = onPasteGo
                        )
                    }
                    if (BrowserSidebarAction.VIEW_SOURCE.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Code,
                            contentDescription = "View source",
                            onClick = onViewSource
                        )
                    }
                    if (BrowserSidebarAction.SAVE_PAGE.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Save,
                            contentDescription = "Save page",
                            onClick = onSavePage
                        )
                    }
                    if (BrowserSidebarAction.SHARE.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.Share,
                            contentDescription = "Share page",
                            onClick = onShare
                        )
                    }
                    if (BrowserSidebarAction.EXTERNAL.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.OpenInNew,
                            contentDescription = "Open in external browser",
                            onClick = onOpenExternal
                        )
                    }
                    if (BrowserSidebarAction.DOWNLOADS.id in visibleActions) {
                        SidebarButton(
                            icon = Icons.Default.FileDownload,
                            contentDescription = "Downloads",
                            onClick = onDownloads
                        )
                    }
                    HorizontalDivider()
                    SidebarButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "Customize quick actions",
                        onClick = onCustomize
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(36.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current
        )
    }
}

@Composable
private fun LinkDialog(
    target: LinkTarget,
    onDownload: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target.isImage) "Image" else "Link") },
        text = {
            Column {
                Text(target.url, maxLines = 2, overflow = TextOverflow.Ellipsis)
                LinkAction(if (target.isImage) "Download image" else "Download link", onDownload)
                LinkAction("Open in new tab", onOpenInNewTab)
                LinkAction("Copy link", onCopy)
                LinkAction("Share link", onShare)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LinkAction(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}

@Composable
private fun MediaSheet(
    media: List<MediaItem>,
    onDownload: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "Media (${media.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(media, key = { it.url }) { item ->
                    ListItem(
                        headlineContent = {
                            Text(
                                mediaName(item.url),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text(item.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            Text(item.mime, style = MaterialTheme.typography.labelSmall)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(onClick = { onDownload(item) })
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TabsSheet(
    tabs: BrowserTabs,
    onSelect: (BrowserTab) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onNew: () -> Unit,
    onNewIncognito: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Tabs",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onNewIncognito) {
                    Icon(Icons.Default.Lock, contentDescription = "New incognito tab")
                }
                IconButton(onClick = onNew) {
                    Icon(Icons.Default.Add, contentDescription = "New tab")
                }
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(tabs.tabs, key = { it.id }) { tab ->
                    ListItem(
                        headlineContent = {
                            Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                if (tab.incognito) "Incognito • ${tab.url}" else tab.url,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingContent = if (tab.incognito) {
                            {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Incognito tab"
                                )
                            }
                        } else {
                            null
                        },
                        trailingContent = {
                            IconButton(onClick = { onClose(tab) }) {
                                Icon(Icons.Default.Close, contentDescription = "Close tab")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (tab.id == tabs.activeId) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                            .combinedClickable(onClick = { onSelect(tab) })
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarksSheet(
    bookmarks: List<Bookmark>,
    canAddCurrent: Boolean,
    onOpen: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onAddCurrent: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onAddCurrent, enabled = canAddCurrent) {
                    Text("Add current page")
                }
            }
            if (bookmarks.isEmpty()) {
                Text(
                    "No bookmarks yet.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(bookmarks, key = { it.id }) { bookmark ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    bookmark.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(bookmark.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            trailingContent = {
                                IconButton(onClick = { onDelete(bookmark) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete bookmark")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onOpen(bookmark) },
                                    onLongClick = { onDelete(bookmark) }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySheet(
    history: List<HistoryEntry>,
    onOpen: (HistoryEntry) -> Unit,
    onDelete: (HistoryEntry) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "History",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear) { Text("Clear all") }
            }
            if (history.isEmpty()) {
                Text(
                    "No history yet.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(history, key = { it.id }) { entry ->
                        ListItem(
                            headlineContent = {
                                Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(entry.url, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            trailingContent = {
                                IconButton(onClick = { onDelete(entry) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete history entry")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onOpen(entry) },
                                    onLongClick = { onDelete(entry) }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FindDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find in page") },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search this page") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() })
            )
        },
        confirmButton = {
            TextButton(onClick = onNext) { Text("Next") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onPrevious) { Text("Previous") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun UserAgentDialog(
    mode: UserAgentMode,
    customUserAgent: String,
    onModeChange: (UserAgentMode) -> Unit,
    onCustomUserAgentChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var custom by remember { mutableStateOf(customUserAgent) }
    val applyAndDismiss = {
        onCustomUserAgentChange(custom)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = applyAndDismiss,
        title = { Text("User agent") },
        text = {
            Column {
                UserAgentMode.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable { onModeChange(option) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = mode == option,
                            onClick = { onModeChange(option) }
                        )
                        Text(option.label)
                    }
                }
                if (mode == UserAgentMode.CUSTOM) {
                    OutlinedTextField(
                        value = custom,
                        onValueChange = { custom = it },
                        label = { Text("Custom user agent") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = applyAndDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun BrowserCrashed(modifier: Modifier, onReload: () -> Unit, onHome: () -> Unit) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("The browser stopped unexpectedly.")
        Row {
            TextButton(onClick = onReload) { Text("Reload") }
            TextButton(onClick = onHome) { Text("Go home") }
        }
    }
}

private fun updateNavigation(view: WebView, tab: BrowserTab) {
    tab.canGoBack = view.canGoBack()
    tab.canGoForward = view.canGoForward()
}

private fun isLoadableScheme(scheme: String?): Boolean =
    scheme.equals("http", ignoreCase = true) ||
        scheme.equals("https", ignoreCase = true) ||
        scheme.equals("about", ignoreCase = true) ||
        scheme.equals("blob", ignoreCase = true) ||
        scheme.equals("view-source", ignoreCase = true)

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) ||
        url.startsWith("https://", ignoreCase = true)

private fun decodeJavascriptString(result: String?): String? =
    runCatching { JSONTokener(result ?: return null).nextValue() as? String }.getOrNull()

private fun injectUserScripts(view: WebView, url: String, scripts: List<UserScript>) {
    scripts.filter { it.enabled && UserScriptMatcher.matches(it.urlPattern, url) }
        .forEach { script ->
            runCatching { view.evaluateJavascript(script.code, null) }
        }
}

private fun titleFor(url: String): String =
    Uri.parse(url).host?.removePrefix("www.") ?: "New tab"

internal fun isBlockedHost(host: String?): Boolean =
    AdBlockList.matches(host, AdBlockList.BUILT_IN)

private fun parseGrabberItems(result: String?): List<GrabberItem> {
    if (result.isNullOrBlank() || result == "null") return emptyList()
    val value = runCatching { JSONTokener(result).nextValue() }.getOrNull()
        ?: return emptyList()
    val array = when (value) {
        is JSONArray -> value
        is String -> runCatching { JSONArray(value) }.getOrNull() ?: return emptyList()
        else -> return emptyList()
    }
    val seen = linkedSetOf<String>()
    return buildList {
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val url = obj.optString("url").trim()
            if (!isHttpUrl(url) || !seen.add(url)) continue
            add(GrabberItem(url, classifyGrabberKind(url, obj.optString("kind"))))
        }
    }.take(MAX_GRABBER_ITEMS)
}

private fun classifyGrabberKind(url: String, rawKind: String): String {
    val path = url.substringBefore('#').substringBefore('?')
    val extension = path.substringAfterLast('/', "").substringAfterLast('.', "").lowercase()
    return when {
        rawKind == "image" || extension in IMAGE_EXTENSIONS -> "image"
        rawKind == "video" || extension in VIDEO_EXTENSIONS -> "video"
        rawKind == "audio" || extension in AUDIO_EXTENSIONS -> "audio"
        rawKind == "file" || extension in FILE_EXTENSIONS -> "file"
        else -> "link"
    }
}

internal fun detectMedia(url: String, headers: Map<String, String>): String? {
    val path = url.substringBefore('#').substringBefore('?')
    val extension = path.substringAfterLast('/', "").substringAfterLast('.', "").lowercase()
    MEDIA_MIME_BY_EXTENSION[extension]?.let { return it }
    val accept = headerValue(headers, "Accept")?.lowercase().orEmpty()
    val contentType = headerValue(headers, "Content-Type")?.lowercase().orEmpty()
    return (accept + "," + contentType)
        .split(',')
        .map { it.substringBefore(';').trim() }
        .firstOrNull { value -> MEDIA_MIME_MARKERS.any { value.contains(it) } }
        ?.takeIf { it.isNotEmpty() }
}

private fun headerValue(headers: Map<String, String>, name: String): String? =
    headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

private fun mediaName(url: String): String {
    val last = runCatching { Uri.parse(url).lastPathSegment }
        .getOrNull()
        ?.substringAfterLast('/')
        ?: return url
    return runCatching { Uri.decode(last) }.getOrDefault(last).ifBlank { url }
}

/** Opens a non-web scheme (intent, mailto, tel, ...) and returns a browser fallback URL if any. */
private fun openExternally(context: Context, uri: Uri): String? {
    val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
        runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }
            .getOrNull()
            ?.sanitizedForBrowser()
    } else {
        Intent(Intent.ACTION_VIEW, uri)
    }
    if (intent == null) {
        Toast.makeText(context, "Can't open this link", Toast.LENGTH_SHORT).show()
        return null
    }
    if (runCatching { context.startActivity(intent) }.isSuccess) return null
    val fallback = safeBrowserFallback(intent.getStringExtra("browser_fallback_url"))
    if (fallback == null) {
        Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
    return fallback
}

/** Drops fields that let a web page target an explicit component or smuggle flags. */
private fun Intent.sanitizedForBrowser(): Intent = apply {
    component = null
    selector = null
    setPackage(null)
    flags = 0
    clipData = null
}

/** Only http(s) fallbacks may be loaded back into the WebView. */
internal fun safeBrowserFallback(url: String?): String? =
    url?.trim()?.takeIf { it.isNotEmpty() }?.toHttpUrlOrNull()?.toString()

private fun openInAnotherApp(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    val chooser = Intent.createChooser(intent, "Open with").apply {
        putExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            arrayOf(ComponentName(context, MainActivity::class.java))
        )
    }
    val started = runCatching { context.startActivity(chooser) }.isSuccess
    if (!started) Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
}

private fun shareLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share link")) }
}

private fun copyLink(context: Context, url: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
}
