package com.s0ph13.drm.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.Status
import com.s0ph13.drm.download.etaSeconds
import com.s0ph13.drm.download.formatDuration
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    vm: MainViewModel,
    prefillUrl: String?,
    onPrefillConsumed: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val items by vm.downloads.collectAsStateWithLifecycle()
    val filteredItems by vm.filteredDownloads.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val downloadFilter by vm.downloadFilter.collectAsStateWithLifecycle()
    val speeds by vm.speeds.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    items.forEach { writer.appendLine(it.url) }
                } ?: error("Cannot open export file")
            }.isSuccess
            Toast.makeText(
                context,
                if (ok) "Exported ${items.size} links" else "Export failed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Cannot open import file")
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, "Import failed", Toast.LENGTH_SHORT).show()
            } else {
                val urls = parseUrls(text)
                if (urls.isEmpty()) {
                    Toast.makeText(context, "No valid links found", Toast.LENGTH_SHORT).show()
                } else {
                    vm.addBatch(urls)
                    Toast.makeText(
                        context,
                        "Added ${urls.size} downloads",
                        Toast.LENGTH_SHORT
                    ).show()
                    showImport = false
                }
            }
        }
    }

    LaunchedEffect(prefillUrl) { if (prefillUrl != null) showAdd = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                actions = {
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export") },
                                enabled = items.isNotEmpty(),
                                onClick = {
                                    showOverflow = false
                                    exportLauncher.launch("downloads.txt")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import") },
                                onClick = {
                                    showOverflow = false
                                    showImport = true
                                }
                            )
                        }
                    }
                    IconButton(onClick = onOpenBrowser) {
                        Icon(Icons.Default.Public, contentDescription = "Browser")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add download")
            }
        }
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
                            onStartNow = { vm.startNow(item.id) },
                            onMoveUp = { vm.moveQueue(item.id, -1) },
                            onMoveDown = { vm.moveQueue(item.id, 1) },
                            onRemove = { vm.remove(item.id) },
                            onOpen = { openFile(context, item) }
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddDialog(
            initialUrl = prefillUrl ?: "",
            onDismiss = { showAdd = false; onPrefillConsumed() },
            onConfirm = { url, name, headers, scheduledAt ->
                vm.add(url, name, headers, scheduledAt)
                showAdd = false
                onPrefillConsumed()
            }
        )
    }

    if (showImport) {
        ImportDialog(
            onDismiss = { showImport = false },
            onConfirm = { urls ->
                vm.addBatch(urls)
                Toast.makeText(context, "Added ${urls.size} downloads", Toast.LENGTH_SHORT).show()
                showImport = false
            },
            onImportFile = {
                importFileLauncher.launch(arrayOf("text/plain", "text/*"))
            }
        )
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    speedBps: Long?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStartNow: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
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
                Status.QUEUED -> item.error?.let { "Queued: $it" } ?: "Queued"
                Status.DOWNLOADING -> "Downloading"
                Status.SCHEDULED -> "Scheduled for ${
                    DateFormat.getDateTimeInstance().format(Date(item.scheduledAt ?: 0L))
                }"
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
                    Status.QUEUED -> {
                        TextButton(onClick = onMoveUp) { Text("Up") }
                        TextButton(onClick = onMoveDown) { Text("Down") }
                        TextButton(onClick = onPause) { Text("Pause") }
                    }
                    Status.DOWNLOADING -> TextButton(onClick = onPause) { Text("Pause") }
                    Status.SCHEDULED -> {
                        TextButton(onClick = onStartNow) { Text("Start now") }
                    }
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
    onConfirm: (url: String, name: String, headers: Map<String, String>, scheduledAt: Long?) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var name by remember { mutableStateOf("") }
    var headersText by remember { mutableStateOf("") }
    var scheduledAt by remember { mutableStateOf<Long?>(null) }
    var showHttpWarning by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val valid = url.trim().toHttpUrlOrNull() != null
    val insecure = url.trim().toHttpUrlOrNull()?.scheme == "http"

    fun submit() {
        onConfirm(
            url.trim(),
            name.trim(),
            parseHeaderLines(headersText),
            scheduledAt
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New download") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                OutlinedTextField(
                    value = headersText,
                    onValueChange = { headersText = it },
                    label = { Text("Custom headers (optional)") },
                    supportingText = { Text("One Name: value pair per line.") },
                    minLines = 2,
                    maxLines = 4
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            pickSchedule(context) { scheduledAt = it }
                        }
                    ) {
                        Text(
                            scheduledAt?.let {
                                DateFormat.getDateTimeInstance().format(Date(it))
                            } ?: "Schedule"
                        )
                    }
                    if (scheduledAt != null) {
                        TextButton(onClick = { scheduledAt = null }) { Text("Clear") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (insecure) showHttpWarning = true else submit()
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
                        submit()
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

@Composable
private fun ImportDialog(
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
    onImportFile: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val urls = parseUrls(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import links") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("One URL per line") },
                    minLines = 6,
                    maxLines = 10,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                TextButton(
                    onClick = {
                        clipboard.getText()?.text?.let { pasted ->
                            text = if (text.isBlank()) pasted else "$text\n$pasted"
                        }
                    }
                ) {
                    Text("Paste from clipboard")
                }
                TextButton(onClick = onImportFile) {
                    Text("Import from file")
                }
                if (urls.isNotEmpty()) {
                    Text("${urls.size} valid link(s)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(urls) }, enabled = urls.isNotEmpty()) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

internal fun parseUrls(text: String): List<String> =
    text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { it.toHttpUrlOrNull()?.toString() }
        .distinct()
        .toList()

private fun parseHeaderLines(text: String): Map<String, String> =
    text.lineSequence().mapNotNull { line ->
        val separator = line.indexOf(':')
        if (separator <= 0) return@mapNotNull null
        val name = line.substring(0, separator).trim()
        val value = line.substring(separator + 1).trim()
        if (name.isEmpty() || value.isEmpty()) null else name to value
    }.toMap()

private fun pickSchedule(context: Context, onPicked: (Long) -> Unit) {
    val now = Calendar.getInstance()
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val selected = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    selected.set(Calendar.HOUR_OF_DAY, hour)
                    selected.set(Calendar.MINUTE, minute)
                    selected.set(Calendar.SECOND, 0)
                    selected.set(Calendar.MILLISECOND, 0)
                    onPicked(selected.timeInMillis)
                },
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE),
                false
            ).show()
        },
        now.get(Calendar.YEAR),
        now.get(Calendar.MONTH),
        now.get(Calendar.DAY_OF_MONTH)
    ).show()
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
