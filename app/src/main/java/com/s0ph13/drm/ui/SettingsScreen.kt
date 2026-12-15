package com.s0ph13.drm.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.PARALLEL_DOWNLOADS_RANGE
import com.s0ph13.drm.data.SEGMENT_CONNECTIONS_RANGE
import com.s0ph13.drm.data.describeFolder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val folder by vm.downloadFolder.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val autoResume by vm.autoResume.collectAsStateWithLifecycle()
    val segmentedDownloads by vm.segmentedDownloads.collectAsStateWithLifecycle()
    val maxParallel by vm.maxParallelDownloads.collectAsStateWithLifecycle()
    val segmentConnections by vm.segmentConnections.collectAsStateWithLifecycle()
    val wifiOnly by vm.wifiOnly.collectAsStateWithLifecycle()
    val speedLimitBps by vm.speedLimitBps.collectAsStateWithLifecycle()

    var speedText by remember { mutableStateOf(formatSpeedLimit(speedLimitBps)) }
    var speedFocused by remember { mutableStateOf(false) }
    LaunchedEffect(speedLimitBps, speedFocused) {
        if (!speedFocused) speedText = formatSpeedLimit(speedLimitBps)
    }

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
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Wi-Fi only", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Wait for Wi-Fi or Ethernet before starting downloads.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = wifiOnly, onCheckedChange = vm::setWifiOnly)
            }
            HorizontalDivider()
            Text("Parallel downloads", style = MaterialTheme.typography.titleSmall)
            Text("$maxParallel at once", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = maxParallel.toFloat(),
                onValueChange = { vm.setMaxParallelDownloads(it.roundToInt()) },
                valueRange = PARALLEL_DOWNLOADS_RANGE.first.toFloat()..
                    PARALLEL_DOWNLOADS_RANGE.last.toFloat(),
                steps = PARALLEL_DOWNLOADS_RANGE.last - PARALLEL_DOWNLOADS_RANGE.first - 1
            )
            HorizontalDivider()
            Text("Range connections", style = MaterialTheme.typography.titleSmall)
            Text(
                if (segmentedDownloads) "$segmentConnections per download"
                else "Enable multi-connection downloads to change this.",
                style = MaterialTheme.typography.bodySmall
            )
            Slider(
                value = segmentConnections.toFloat(),
                onValueChange = { vm.setSegmentConnections(it.roundToInt()) },
                valueRange = SEGMENT_CONNECTIONS_RANGE.first.toFloat()..
                    SEGMENT_CONNECTIONS_RANGE.last.toFloat(),
                steps = SEGMENT_CONNECTIONS_RANGE.last - SEGMENT_CONNECTIONS_RANGE.first - 1,
                enabled = segmentedDownloads
            )
            HorizontalDivider()
            Text("Speed limit", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = speedText,
                onValueChange = { text ->
                    speedText = text
                    parseSpeedLimit(text)?.let(vm::setSpeedLimitBps)
                },
                label = { Text("KB/s or MB/s") },
                supportingText = { Text("0 or blank means unlimited.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { speedFocused = it.isFocused }
            )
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

private fun parseSpeedLimit(text: String): Long? {
    val cleaned = text.trim().lowercase().replace(" ", "")
    if (cleaned.isEmpty() || cleaned == "0") return 0L
    val number = Regex("""([0-9]+(?:\.[0-9]+)?)""")
        .find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
    val multiplier = if (cleaned.contains("mb")) 1024L * 1024L else 1024L
    return (number * multiplier).toLong().coerceAtLeast(0L)
}

private fun formatSpeedLimit(bytesPerSecond: Long): String = when {
    bytesPerSecond <= 0L -> "0"
    bytesPerSecond % (1024L * 1024L) == 0L -> "${bytesPerSecond / (1024L * 1024L)} MB/s"
    else -> "${(bytesPerSecond / 1024L).coerceAtLeast(1L)} KB/s"
}
