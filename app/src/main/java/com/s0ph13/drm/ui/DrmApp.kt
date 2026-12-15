package com.s0ph13.drm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

private enum class Screen { DOWNLOADS, BROWSER, BROWSER_SETTINGS, SETTINGS }

/** Root of the UI: swaps between downloads, the in-app browser, and settings. */
@Composable
fun DrmApp(vm: MainViewModel, prefillUrl: String?, onPrefillConsumed: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.DOWNLOADS) }
    var browserUrl by rememberSaveable { mutableStateOf(BROWSER_HOME_URL) }
    val browserTabs = remember { BrowserTabs(browserUrl) }

    LaunchedEffect(prefillUrl) {
        if (prefillUrl != null) screen = Screen.DOWNLOADS
    }

    when (screen) {
        Screen.DOWNLOADS -> DownloadsScreen(
            vm = vm,
            prefillUrl = prefillUrl,
            onPrefillConsumed = onPrefillConsumed,
            onOpenBrowser = { screen = Screen.BROWSER },
            onOpenSettings = { screen = Screen.SETTINGS }
        )

        Screen.BROWSER -> BrowserScreen(
            vm = vm,
            tabs = browserTabs,
            onUrlChange = { browserUrl = it },
            onDownload = { url, mime, headers -> vm.add(url, "", headers, contentType = mime) },
            onOpenBrowserSettings = { screen = Screen.BROWSER_SETTINGS },
            onBackAtRoot = { screen = Screen.DOWNLOADS }
        )

        Screen.BROWSER_SETTINGS -> BrowserSettingsScreen(
            vm = vm,
            blockedCount = browserTabs.active.blockedCount,
            onBack = { screen = Screen.BROWSER }
        )

        Screen.SETTINGS -> SettingsScreen(
            vm = vm,
            onBack = { screen = Screen.DOWNLOADS }
        )
    }
}
