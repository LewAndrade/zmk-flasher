package dev.lewandrade.zmkflasher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.lewandrade.zmkflasher.data.ArtifactInfo
import dev.lewandrade.zmkflasher.data.RepoSettings
import dev.lewandrade.zmkflasher.usb.ConnectedBootloader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlasherScreen(
    state: FlasherUiState,
    onSync: () -> Unit,
    onRefreshUsb: () -> Unit,
    onFlashUsb: (ArtifactInfo, ConnectedBootloader) -> Unit,
    onFlashSaf: (ArtifactInfo) -> Unit,
    onSaveSettings: (RepoSettings) -> Unit,
    onDismissBanner: () -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ZMK Flasher", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                actions = {
                    IconButton(onClick = onSync, enabled = !state.isSyncing) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Sync latest build")
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isSyncing && state.syncStatus.isNotBlank()) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = state.syncStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.error?.let { err ->
                StatusBanner(text = err, isError = true, onDismiss = onDismissBanner)
            }
            state.message?.let { msg ->
                StatusBanner(text = msg, isError = false, onDismiss = onDismissBanner)
            }

            UsbBootloaderCard(bootloader = state.bootloader, onRefresh = onRefreshUsb)

            BuildInfoCard(state = state, onSync = onSync)

            val manifest = state.manifest
            if (manifest != null) {
                val orderedKeys = listOf("left", "right", "reset").filter { manifest.artifacts.containsKey(it) }
                for (key in orderedKeys) {
                    val artifact = manifest.artifacts[key] ?: continue
                    val title = when (key) {
                        "left" -> "Left Half"
                        "right" -> "Right Half"
                        "reset" -> "Settings Reset"
                        else -> key
                    }
                    ArtifactCard(
                        title = title,
                        artifact = artifact,
                        isCached = state.cachedKeys.contains(key),
                        isFlashed = state.flashedShas[key]?.equals(artifact.sha256, ignoreCase = true) == true,
                        bootloader = state.bootloader,
                        onFlashUsb = { target -> onFlashUsb(artifact, target) },
                        onFlashSaf = { onFlashSaf(artifact) },
                    )
                }
            } else if (!state.isSyncing) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("No build downloaded yet", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Press P in Emacs (or run scripts/zmk-build.sh both --publish), then tap Sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    state.flashProgress?.let { progress ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Flashing ${progress.fileName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val frac = if (progress.totalBlocks > 0) {
                        progress.writtenBlocks.toFloat() / progress.totalBlocks.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { frac.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(progress.status, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {},
        )
    }

    if (showSettings) {
        SettingsDialog(
            current = state.settings,
            onDismiss = { showSettings = false },
            onSave = {
                showSettings = false
                onSaveSettings(it)
            },
        )
    }
}

@Composable
private fun StatusBanner(text: String, isError: Boolean, onDismiss: () -> Unit) {
    val container = if (isError) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val fg = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = container,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = text, color = fg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("OK", color = fg) }
        }
    }
}

@Composable
private fun UsbBootloaderCard(bootloader: ConnectedBootloader?, onRefresh: () -> Unit) {
    val connected = bootloader != null
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (connected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                tint = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (connected) "Bootloader connected" else "Waiting for keyboard",
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bootloader?.displayName
                        ?: "Plug in a Sofle half via USB-C and double-tap reset",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRefresh) {
                Text("Scan")
            }
        }
    }
}

@Composable
private fun BuildInfoCard(state: FlasherUiState, onSync: () -> Unit) {
    val manifest = state.manifest
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${state.settings.repoSlug} @ ${state.settings.releaseTag}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSync, enabled = !state.isSyncing) {
                    Text("Sync")
                }
            }
            if (manifest != null) {
                val dirtyTag = if (manifest.git.dirty) " (local edits)" else ""
                Text(
                    text = "${manifest.git.sha}$dirtyTag  ${manifest.git.message}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Built ${formatTimestamp(manifest.builtAt)}  ·  ${manifest.board}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ArtifactCard(
    title: String,
    artifact: ArtifactInfo,
    isCached: Boolean,
    isFlashed: Boolean,
    bootloader: ConnectedBootloader?,
    onFlashUsb: (ConnectedBootloader) -> Unit,
    onFlashSaf: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${artifact.file}  ·  ${artifact.size / 1024} KB  ·  ${artifact.sha256.take(10)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color = if (isFlashed) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = if (isFlashed) "Flashed" else if (isCached) "Ready" else "Not cached",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { bootloader?.let(onFlashUsb) },
                    enabled = isCached && bootloader != null,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Flash USB")
                }
                OutlinedButton(
                    onClick = onFlashSaf,
                    enabled = isCached,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Drive (SAF)")
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    current: RepoSettings,
    onDismiss: () -> Unit,
    onSave: (RepoSettings) -> Unit,
) {
    var repo by remember { mutableStateOf(current.repoSlug) }
    var tag by remember { mutableStateOf(current.releaseTag) }
    var token by remember { mutableStateOf(current.githubToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Firmware source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = repo,
                    onValueChange = { repo = it },
                    label = { Text("GitHub repo (owner/name)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Release tag") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("GitHub token (optional, private repos)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(RepoSettings(repo, tag, token)) }) {
                Text("Save & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatTimestamp(iso: String): String = runCatching {
    val instant = Instant.parse(iso)
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(instant)
}.getOrDefault(iso)
