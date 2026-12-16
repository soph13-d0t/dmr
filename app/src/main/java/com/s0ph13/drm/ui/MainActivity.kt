package com.s0ph13.drm.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.AppTheme
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()
    private var sharedUrl by mutableStateOf<String?>(null)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyWindowBackground(vm.theme.value)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleIntent(intent)
        setContent {
            val theme by vm.theme.collectAsStateWithLifecycle()
            val dark = theme.isDark()
            val background = theme.resolveColorScheme().background.toArgb()
            LaunchedEffect(dark, background) {
                window.setBackgroundDrawable(ColorDrawable(background))
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            DrmTheme(theme) {
                DrmApp(
                    vm = vm,
                    prefillUrl = sharedUrl,
                    onPrefillConsumed = { sharedUrl = null }
                )
            }
        }
    }

    /** Matches the Compose surface so a cold start doesn't flash the wrong background. */
    private fun applyWindowBackground(theme: AppTheme) {
        val night = resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val scheme = if (theme == AppTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (night) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
        } else {
            theme.colorScheme(night)
        }
        window.setBackgroundDrawable(ColorDrawable(scheme.background.toArgb()))
    }

    override fun onResume() {
        super.onResume()
        if (!vm.smartDownloadEnabled.value || sharedUrl != null) return
        val text = getSystemService(ClipboardManager::class.java)
            ?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(this)
            ?.toString()
            ?.trim()
        val url = text?.let(::firstUrl)?.takeIf { it.toHttpUrlOrNull() != null } ?: return
        if (url == lastClipboardUrl) return
        lastClipboardUrl = url
        sharedUrl = url
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        sharedUrl = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(::firstUrl)
            Intent.ACTION_VIEW -> intent.dataString?.trim()?.takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    /** Browsers may share "Title\nURL"; keep just the first http(s) link when one is present. */
    private fun firstUrl(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return URL_PATTERN.find(trimmed)?.value ?: trimmed
    }

    private companion object {
        val URL_PATTERN = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
        var lastClipboardUrl: String? = null
    }
}
