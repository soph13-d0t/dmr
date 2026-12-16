package com.s0ph13.drm.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.s0ph13.drm.data.AppTheme
import com.s0ph13.drm.data.LOW_BATTERY_PERCENT_RANGE
import com.s0ph13.drm.data.MIN_FREE_STORAGE_MB_RANGE
import com.s0ph13.drm.data.PARALLEL_DOWNLOADS_RANGE
import com.s0ph13.drm.data.SiteCredential
import com.s0ph13.drm.data.SEGMENT_CONNECTIONS_RANGE
import com.s0ph13.drm.data.describeFolder
import com.s0ph13.drm.download.originKey
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.DateFormat
import java.util.Date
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
    val pauseOnLowBattery by vm.pauseOnLowBattery.collectAsStateWithLifecycle()
    val lowBatteryPercent by vm.lowBatteryPercent.collectAsStateWithLifecycle()
    val pauseOnLowStorage by vm.pauseOnLowStorage.collectAsStateWithLifecycle()
    val minFreeStorageMb by vm.minFreeStorageMb.collectAsStateWithLifecycle()
    val speedLimitBps by vm.speedLimitBps.collectAsStateWithLifecycle()
    val smartDownloadEnabled by vm.smartDownloadEnabled.collectAsStateWithLifecycle()
    val siteCredentials by vm.siteCredentials.collectAsStateWithLifecycle()
    val adBlockListUrl by vm.adBlockListUrl.collectAsStateWithLifecycle()
    val adBlockLastUpdate by vm.adBlockLastUpdate.collectAsStateWithLifecycle()

    var speedText by remember { mutableStateOf(formatSpeedLimit(speedLimitBps)) }
    var speedFocused by remember { mutableStateOf(false) }
    LaunchedEffect(speedLimitBps, speedFocused) {
        if (!speedFocused) speedText = formatSpeedLimit(speedLimitBps)
    }
    var filterUrl by remember { mutableStateOf(adBlockListUrl) }
    var filterFocused by remember { mutableStateOf(false) }
    var filterUpdating by remember { mutableStateOf(false) }
    var filterStatus by remember { mutableStateOf<String?>(null) }
    var credentialDialogOpen by remember { mutableStateOf(false) }
    var editingCredential by remember { mutableStateOf<SiteCredential?>(null) }
    var deletingCredential by remember { mutableStateOf<SiteCredential?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(adBlockListUrl, filterFocused) {
        if (!filterFocused) filterUrl = adBlockListUrl
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setDownloadFolder(uri)
    }
    val current = folder?.let { describeFolder(it) }
        ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Downloads (default)"
        else "App storage (default)"

    BackHandler(onBack = onBack)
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppTheme.entries.forEach { option ->
                    ThemeRow(
                        option = option,
                        selected = option == theme,
                        onClick = { vm.setTheme(option) }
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
                    Text("Smart download", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Offer to download a link copied to the clipboard when the app comes to the foreground.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = smartDownloadEnabled,
                    onCheckedChange = vm::setSmartDownloadEnabled
                )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pause on low battery", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Wait for charging or a battery level above the threshold.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = pauseOnLowBattery,
                    onCheckedChange = vm::setPauseOnLowBattery
                )
            }
            if (pauseOnLowBattery) {
                Text("Battery threshold: $lowBatteryPercent%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = lowBatteryPercent.toFloat(),
                    onValueChange = { vm.setLowBatteryPercent(it.roundToInt()) },
                    valueRange = LOW_BATTERY_PERCENT_RANGE.first.toFloat()..
                        LOW_BATTERY_PERCENT_RANGE.last.toFloat(),
                    steps = LOW_BATTERY_PERCENT_RANGE.last - LOW_BATTERY_PERCENT_RANGE.first - 1
                )
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pause on low storage", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Wait until the download folder has enough free space.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = pauseOnLowStorage,
                    onCheckedChange = vm::setPauseOnLowStorage
                )
            }
            if (pauseOnLowStorage) {
                Text(
                    "Keep at least $minFreeStorageMb MB free",
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(
                    value = minFreeStorageMb.toFloat(),
                    onValueChange = { vm.setMinFreeStorageMb(it.roundToInt()) },
                    valueRange = MIN_FREE_STORAGE_MB_RANGE.first.toFloat()..
                        MIN_FREE_STORAGE_MB_RANGE.last.toFloat(),
                    steps = MIN_FREE_STORAGE_MB_RANGE.last - MIN_FREE_STORAGE_MB_RANGE.first - 1
                )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Site logins", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "HTTPS Basic credentials used when a download origin asks for a login.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(
                    onClick = {
                        editingCredential = null
                        credentialDialogOpen = true
                    }
                ) {
                    Text("Add")
                }
            }
            if (siteCredentials.isEmpty()) {
                Text("No saved logins.", style = MaterialTheme.typography.bodySmall)
            } else {
                siteCredentials.forEach { credential ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(credential.origin, style = MaterialTheme.typography.bodyLarge)
                            Text(credential.username, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(
                            onClick = {
                                editingCredential = credential
                                credentialDialogOpen = true
                            }
                        ) {
                            Text("Edit")
                        }
                        TextButton(onClick = { deletingCredential = credential }) {
                            Text("Delete")
                        }
                    }
                }
            }
            HorizontalDivider()
            Text("Ad-block filter list", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = filterUrl,
                onValueChange = {
                    filterUrl = it
                    vm.setAdBlockListUrl(it)
                },
                label = { Text("Hosts file URL") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { filterFocused = it.isFocused }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    enabled = !filterUpdating && filterUrl.isNotBlank(),
                    onClick = {
                        filterUpdating = true
                        filterStatus = null
                        scope.launch {
                            val result = vm.updateAdBlockList()
                            filterStatus = result.fold(
                                onSuccess = { "Updated $it hosts" },
                                onFailure = { it.message ?: "Update failed" }
                            )
                            filterUpdating = false
                        }
                    }
                ) {
                    Text(if (filterUpdating) "Updating..." else "Update list")
                }
                Text(
                    if (adBlockLastUpdate > 0L) {
                        "Last update: " + DateFormat.getDateTimeInstance()
                            .format(Date(adBlockLastUpdate))
                    } else {
                        "Using the built-in list"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            filterStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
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

    if (credentialDialogOpen) {
        SiteCredentialDialog(
            initial = editingCredential,
            onDismiss = { credentialDialogOpen = false },
            onSave = { credential ->
                vm.saveSiteCredential(editingCredential?.origin, credential)
                credentialDialogOpen = false
            }
        )
    }

    deletingCredential?.let { credential ->
        AlertDialog(
            onDismissRequest = { deletingCredential = null },
            title = { Text("Delete login?") },
            text = { Text("Remove the saved login for ${credential.origin}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSiteCredential(credential.origin)
                        deletingCredential = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCredential = null }) { Text("Cancel") }
            }
        )
    }
}

private fun AppTheme.label(): String = when (this) {
    AppTheme.SYSTEM -> "System"
    AppTheme.LIGHT -> "Light"
    AppTheme.DARK -> "Dark"
    AppTheme.AMOLED -> "AMOLED"
    AppTheme.OCEAN -> "Ocean"
    AppTheme.FOREST -> "Forest"
    AppTheme.SUNSET -> "Sunset"
    AppTheme.DYNAMIC -> "Dynamic"
}

@Composable
private fun ThemeRow(option: AppTheme, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
            )
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThemeSwatch(option.resolveColorScheme())
        Spacer(Modifier.width(12.dp))
        Text(option.label(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun ThemeSwatch(colors: ColorScheme) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    ) {
        Box(Modifier.width(28.dp).height(24.dp).background(colors.background))
        Box(Modifier.width(14.dp).height(24.dp).background(colors.primary))
        Box(Modifier.width(8.dp).height(24.dp).background(colors.secondary))
    }
}

@Composable
private fun SiteCredentialDialog(
    initial: SiteCredential?,
    onDismiss: () -> Unit,
    onSave: (SiteCredential) -> Unit
) {
    var origin by remember(initial?.origin) { mutableStateOf(initial?.origin.orEmpty()) }
    var username by remember(initial?.origin) { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember(initial?.origin) { mutableStateOf(initial?.password.orEmpty()) }
    val normalizedOrigin = normalizeCredentialOrigin(origin)
    val valid = normalizedOrigin != null && username.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add site login" else "Edit site login") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("HTTPS origin") },
                    supportingText = { Text("For example https://example.com") },
                    singleLine = true,
                    isError = origin.isNotBlank() && normalizedOrigin == null
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    isError = username.isBlank()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        SiteCredential(
                            origin = requireNotNull(normalizedOrigin),
                            username = username.trim(),
                            password = password
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

internal fun normalizeCredentialOrigin(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    val url = withScheme.toHttpUrlOrNull() ?: return null
    if (!url.scheme.equals("https", ignoreCase = true)) return null
    return url.originKey()
}

internal fun parseSpeedLimit(text: String): Long? {
    val cleaned = text.trim().lowercase().replace(" ", "")
    if (cleaned.isEmpty() || cleaned == "0") return 0L
    val number = Regex("""([0-9]+(?:\.[0-9]+)?)""")
        .find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
    val multiplier = if (cleaned.contains("mb")) 1024L * 1024L else 1024L
    return (number * multiplier).toLong().coerceAtLeast(0L)
}

internal fun formatSpeedLimit(bytesPerSecond: Long): String = when {
    bytesPerSecond <= 0L -> "0"
    bytesPerSecond % (1024L * 1024L) == 0L -> "${bytesPerSecond / (1024L * 1024L)} MB/s"
    else -> "${(bytesPerSecond / 1024L).coerceAtLeast(1L)} KB/s"
}
