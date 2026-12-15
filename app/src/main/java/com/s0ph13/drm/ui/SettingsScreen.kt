package com.s0ph13.drm.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.describeFolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val folder by vm.downloadFolder.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val autoResume by vm.autoResume.collectAsStateWithLifecycle()
    val segmentedDownloads by vm.segmentedDownloads.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setDownloadFolder(uri)
    }
    val current = folder?.let { describeFolder(it) }
        ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Downloads (default)"
        else "App storage (default)"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Theme", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.entries.forEach { option ->
                    FilterChip(
                        selected = option == theme,
                        onClick = { vm.setTheme(option) },
                        label = { Text(option.label()) }
                    )
                }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Resume on app start", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Continue downloads that were interrupted when the app last closed.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = autoResume, onCheckedChange = vm::setAutoResume)
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Multi-connection downloads", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Use parallel HTTP range requests when the server supports them.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = segmentedDownloads, onCheckedChange = vm::setSegmentedDownloads)
            }
            HorizontalDivider()
            Text("Download location", style = MaterialTheme.typography.titleSmall)
            Text(current, style = MaterialTheme.typography.bodyLarge)
            Text(
                "Finished downloads are saved here. Downloads in progress are kept in " +
                    "app storage so they can resume, and move when they finish.",
                style = MaterialTheme.typography.bodySmall
            )
            Row {
                TextButton(onClick = { picker.launch(null) }) { Text("Choose folder") }
                if (folder != null) {
                    TextButton(onClick = vm::resetDownloadFolder) { Text("Use default") }
                }
            }
        }
    }
}

private fun AppTheme.label(): String = when (this) {
    AppTheme.SYSTEM -> "System"
    AppTheme.LIGHT -> "Light"
    AppTheme.AMOLED -> "AMOLED"
}
