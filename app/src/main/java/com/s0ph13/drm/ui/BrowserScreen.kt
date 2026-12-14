package com.s0ph13.drm.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

const val BROWSER_HOME_URL = "https://duckduckgo.com/"

/**
 * Minimal in-app browser. Navigation that a page turns into a download is handed to
 * [onDownload]; the last visited URL is reported through [onUrlChange] so it survives
 * switching tabs.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    initialUrl: String,
    onUrlChange: (String) -> Unit,
    onDownload: (String) -> Unit,
    onBackAtRoot: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val currentOnUrlChange by rememberUpdatedState(onUrlChange)
    val currentOnDownload by rememberUpdatedState(onDownload)
    val currentOnBackAtRoot by rememberUpdatedState(onBackAtRoot)

    var webView by remember { mutableStateOf<WebView?>(null) }
    var input by rememberSaveable { mutableStateOf(initialUrl) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var pendingHttpDownload by remember { mutableStateOf<String?>(null) }

    fun navigate(raw: String) {
        val url = normalizeUrl(raw) ?: return
        input = url
        focusManager.clearFocus()
        webView?.loadUrl(url)
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else currentOnBackAtRoot()
    }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { webView?.goBack() }, enabled = canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    IconButton(onClick = { webView?.goForward() }, enabled = canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Search or enter address") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { navigate(input) }),
                        trailingIcon = {
                            if (loading) {
                                IconButton(onClick = { webView?.stopLoading() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Stop")
                                }
                            } else {
                                IconButton(onClick = { webView?.reload() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reload")
                                }
                            }
                        }
                    )
                }
            }
        },
        bottomBar = bottomBar
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                                canGoBack = view.canGoBack()
                                canGoForward = view.canGoForward()
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                canGoBack = view.canGoBack()
                                canGoForward = view.canGoForward()
                                if (url != null) {
                                    input = url
                                    currentOnUrlChange(url)
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                val scheme = request.url.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") return false
                                return runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                                    true
                                }.getOrDefault(false)
                            }
                        }
                        webChromeClient = WebChromeClient()
                        setDownloadListener { url, _, _, _, _ ->
                            when (runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()) {
                                "https" -> {
                                    currentOnDownload(url)
                                    Toast.makeText(context, "Added to downloads", Toast.LENGTH_SHORT).show()
                                }
                                "http" -> pendingHttpDownload = url
                                else -> Toast.makeText(context, "This download isn't supported", Toast.LENGTH_SHORT).show()
                            }
                        }
                        loadUrl(initialUrl)
                        webView = this
                    }
                },
                onRelease = { it.destroy() }
            )
        }
    }

    pendingHttpDownload?.let { url ->
        AlertDialog(
            onDismissRequest = { pendingHttpDownload = null },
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
                        pendingHttpDownload = null
                        currentOnDownload(url)
                        Toast.makeText(context, "Added to downloads", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingHttpDownload = null }) { Text("Cancel") }
            }
        )
    }
}

/** Turns typed text into a URL: bare hosts get https, anything else becomes a web search. */
private fun normalizeUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return trimmed
    }
    return if (!trimmed.contains(' ') && trimmed.contains('.')) {
        "https://$trimmed"
    } else {
        "https://duckduckgo.com/?q=" + URLEncoder.encode(trimmed, "UTF-8")
    }
}
