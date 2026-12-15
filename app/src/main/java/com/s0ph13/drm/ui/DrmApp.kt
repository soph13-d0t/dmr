package com.s0ph13.drm.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

private enum class Screen { DOWNLOADS, BROWSER }

/** Root of the UI: swaps between the download list and the in-app browser. */
@Composable
fun DrmApp(vm: MainViewModel, prefillUrl: String?, onPrefillConsumed: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.DOWNLOADS) }
    var browserUrl by rememberSaveable { mutableStateOf(BROWSER_HOME_URL) }
    val browserTabs = remember { BrowserTabs(browserUrl) }

    val bottomBar: @Composable () -> Unit = {
        NavigationBar {
            NavigationBarItem(
                selected = screen == Screen.DOWNLOADS,
                onClick = { screen = Screen.DOWNLOADS },
                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                label = { Text("Downloads") }
            )
            NavigationBarItem(
                selected = screen == Screen.BROWSER,
                onClick = { screen = Screen.BROWSER },
                icon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text("Browser") }
            )
        }
    }

    when (screen) {
        Screen.DOWNLOADS -> DownloadsScreen(
            vm = vm,
            prefillUrl = prefillUrl,
            onPrefillConsumed = onPrefillConsumed,
            bottomBar = bottomBar
        )

        Screen.BROWSER -> BrowserScreen(
            vm = vm,
            tabs = browserTabs,
            onUrlChange = { browserUrl = it },
            onDownload = { url -> vm.add(url, "") },
            onBackAtRoot = { screen = Screen.DOWNLOADS },
            bottomBar = bottomBar
        )
    }
}
