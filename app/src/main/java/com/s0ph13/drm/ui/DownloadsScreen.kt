package com.s0ph13.drm.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.Status
import com.s0ph13.drm.data.describeFolder
import com.s0ph13.drm.download.etaSeconds
import com.s0ph13.drm.download.formatDuration
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    vm: MainViewModel,
    prefillUrl: String?,
    onPrefillConsumed: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val items by vm.downloads.collectAsStateWithLifecycle()
    val filteredItems by vm.filteredDownloads.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val downloadFilter by vm.downloadFilter.collectAsStateWithLifecycle()
    val speeds by vm.speeds.collectAsStateWithLifecycle()
    val folder by vm.downloadFolder.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val autoResume by vm.autoResume.collectAsStateWithLifecycle()
    val segmentedDownloads by vm.segmentedDownloads.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(prefillUrl) { if (prefillUrl != null) showAdd = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add download")
            }
        },
        bottomBar = bottomBar
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = vm::setSearchQuery,
                label = { Text("Search downloads") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(top = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = downloadFilter == filter,
                        onClick = { vm.setDownloadFilter(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (items.isEmpty()) "No downloads yet. Tap + or share a link to this app."
                        else "No downloads match your search."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        DownloadRow(
                            item = item,
                            speedBps = speeds[item.id],
                            onPause = { vm.pause(item.id) },
                            onResume = { vm.resume(item.id) },
                            onRemove = { vm.remove(item.id) },
                            onOpen = { openFile(context, item) }
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            theme = theme,
            folder = folder,
            autoResume = autoResume,
            segmentedDownloads = segmentedDownloads,
            onThemeChange = vm::setTheme,
            onAutoResumeChange = vm::setAutoResume,
            onSegmentedDownloadsChange = vm::setSegmentedDownloads,
            onChoose = { vm.setDownloadFolder(it); showSettings = false },
            onReset = { vm.resetDownloadFolder(); showSettings = false },
            onDismiss = { showSettings = false }
        )
    }

    if (showAdd) {
        AddDialog(
            initialUrl = prefillUrl ?: "",
            onDismiss = { showAdd = false; onPrefillConsumed() },
            onConfirm = { url, name ->
                vm.add(url, name)
                showAdd = false
                onPrefillConsumed()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsDialog(
    theme: AppTheme,
    folder: String?,
    autoResume: Boolean,
    segmentedDownloads: Boolean,
    onThemeChange: (AppTheme) -> Unit,
    onAutoResumeChange: (Boolean) -> Unit,
    onSegmentedDownloadsChange: (Boolean) -> Unit,
    onChoose: (Uri) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onChoose(uri)
    }
    val current = folder?.let { describeFolder(it) }
        ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Downloads (default)"
        else "App storage (default)"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { option ->
                        FilterChip(
                            selected = option == theme,
                            onClick = { onThemeChange(option) },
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
                    Switch(checked = autoResume, onCheckedChange = onAutoResumeChange)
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
                    Switch(
                        checked = segmentedDownloads,
                        onCheckedChange = onSegmentedDownloadsChange
                    )
                }
                HorizontalDivider()
                Text("Download location", style = MaterialTheme.typography.titleSmall)
                Text(current, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Finished downloads are saved here. Downloads in progress are kept in " +
                        "app storage so they can resume, and move when they finish.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (folder != null) {
                    TextButton(onClick = onReset) { Text("Use default") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { picker.launch(null) }) { Text("Choose folder") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun AppTheme.label(): String = when (this) {
    AppTheme.SYSTEM -> "System"
    AppTheme.LIGHT -> "Light"
    AppTheme.AMOLED -> "AMOLED"
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    speedBps: Long?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit
) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                item.fileName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))

            if (item.status != Status.COMPLETED) {
                if (item.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = { (item.downloadedBytes.toFloat() / item.totalBytes).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (item.status == Status.DOWNLOADING) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(4.dp))
            }

            val done = Formatter.formatShortFileSize(context, item.downloadedBytes)
            val total = if (item.totalBytes > 0) Formatter.formatShortFileSize(context, item.totalBytes) else "?"
            val label = when (item.status) {
                Status.QUEUED -> "Queued"
                Status.DOWNLOADING -> "Downloading"
                Status.PAUSED -> "Paused"
                Status.COMPLETED -> "Completed"
                Status.FAILED -> buildString {
                    append("Failed: ${item.error ?: "unknown error"}")
                    if (item.retryOnReconnect) append(" • retries when back online")
                }
            }
            val rate = if (item.status == Status.DOWNLOADING && speedBps != null && speedBps > 0) {
                val eta = if (item.totalBytes > 0)
                    etaSeconds(item.totalBytes - item.downloadedBytes, speedBps) else null
                buildString {
                    append(" • ${Formatter.formatShortFileSize(context, speedBps)}/s")
                    if (eta != null) append(" • ${formatDuration(eta)} left")
                }
            } else ""
            Text(
                if (item.status == Status.COMPLETED) "$label • $total" else "$label • $done / $total$rate",
                style = MaterialTheme.typography.bodySmall
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (item.status) {
                    Status.QUEUED, Status.DOWNLOADING -> TextButton(onClick = onPause) { Text("Pause") }
                    Status.PAUSED -> TextButton(onClick = onResume) { Text("Resume") }
                    Status.FAILED -> TextButton(onClick = onResume) { Text("Retry") }
                    Status.COMPLETED -> TextButton(onClick = onOpen) { Text("Open") }
                }
                TextButton(onClick = onRemove) {
                    Text(if (item.status == Status.COMPLETED) "Delete" else "Cancel")
                }
            }
        }
    }
}

@Composable
private fun AddDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (url: String, name: String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var name by remember { mutableStateOf("") }
    var showHttpWarning by remember { mutableStateOf(false) }
    val valid = url.trim().toHttpUrlOrNull() != null
    val insecure = url.trim().toHttpUrlOrNull()?.scheme == "http"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New download") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    isError = url.isNotBlank() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("File name (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (insecure) showHttpWarning = true else onConfirm(url.trim(), name.trim())
                },
                enabled = valid
            ) {
                Text("Download")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showHttpWarning) {
        AlertDialog(
            onDismissRequest = { showHttpWarning = false },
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
                        showHttpWarning = false
                        onConfirm(url.trim(), name.trim())
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHttpWarning = false }) { Text("Cancel") }
            }
        )
    }
}

private fun openFile(context: Context, item: DownloadItem) {
    val uri: Uri
    val mime: String
    if (item.publicUri != null) {
        uri = Uri.parse(item.publicUri)
        mime = context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(item.fileName.substringAfterLast('.', "").lowercase())
            ?: "*/*"
        val exists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (!exists) {
            Toast.makeText(context, "File no longer exists", Toast.LENGTH_SHORT).show()
            return
        }
    } else {
        val file = File(item.filePath)
        if (!file.exists()) {
            Toast.makeText(context, "File no longer exists", Toast.LENGTH_SHORT).show()
            return
        }
        uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    }
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
    }
}
