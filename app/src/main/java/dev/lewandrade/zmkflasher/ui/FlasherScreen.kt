package dev.lewandrade.zmkflasher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lewandrade.zmkflasher.BuildConfig
import dev.lewandrade.zmkflasher.data.AppUpdateInfo
import dev.lewandrade.zmkflasher.data.ArtifactInfo
import dev.lewandrade.zmkflasher.data.BuildReleaseSummary
import dev.lewandrade.zmkflasher.data.FirmwareManifest
import dev.lewandrade.zmkflasher.data.RepoSettings
import dev.lewandrade.zmkflasher.data.ThemeMode
import dev.lewandrade.zmkflasher.usb.ConnectedBootloader
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlasherScreen(
    state: FlasherUiState,
    onSync: () -> Unit,
    onRefreshUsb: () -> Unit,
    onCycleTheme: () -> Unit,
    onFlashUsb: (ArtifactInfo, ConnectedBootloader) -> Unit,
    onFlashSaf: (ArtifactInfo) -> Unit,
    onSelectRelease: (BuildReleaseSummary, () -> Unit) -> Unit,
    onSelectCached: (FirmwareManifest, () -> Unit) -> Unit,
    onSaveSettings: (RepoSettings) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onInstallAppUpdate: (AppUpdateInfo) -> Unit,
    onDismissBanner: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    val themeIcon = when (state.settings.themeMode) {
        ThemeMode.SYSTEM -> ZmkIcons.AutoTheme
        ThemeMode.LIGHT -> ZmkIcons.Sun
        ThemeMode.DARK -> ZmkIcons.Moon
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ZmkIcons.SplitKeyboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "ZMK Flasher",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                actions = {
                    IconButton(onClick = onCycleTheme) {
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = "Theme: ${state.settings.themeMode.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(onClick = onSync, enabled = !state.isSyncing) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(19.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Sync builds",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding(),
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(ZmkIcons.Bolt, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            label = { Text("Flash", maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(ZmkIcons.History, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            label = {
                                val count = maxOf(state.history.size, state.cachedManifestsByTag.size)
                                Text(if (count > 0) "History ($count)" else "History", maxLines = 1)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isSyncing && state.syncStatus.isNotBlank()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                )
                Text(
                    text = state.syncStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.availableUpdate?.let { update ->
                AppUpdateCard(
                    update = update,
                    downloading = state.updateDownload != null,
                    onUpdate = { onInstallAppUpdate(update) },
                )
            }

            state.error?.let { err ->
                StatusBanner(text = err, isError = true, onDismiss = onDismissBanner)
            }
            state.message?.let { msg ->
                StatusBanner(text = msg, isError = false, onDismiss = onDismissBanner)
            }

            if (selectedTab == 0) {
                FlashTabContent(
                    state = state,
                    onRefreshUsb = onRefreshUsb,
                    onBackToLatest = {
                        state.history.firstOrNull()?.let { latest ->
                            onSelectRelease(latest) {}
                        } ?: onSync()
                    },
                    onFlashUsb = onFlashUsb,
                    onFlashSaf = onFlashSaf,
                )
            } else {
                HistoryTabContent(
                    state = state,
                    onSelectRelease = { rel -> onSelectRelease(rel) { selectedTab = 0 } },
                    onSelectCached = { m -> onSelectCached(m) { selectedTab = 0 } },
                )
            }

            Spacer(Modifier.height(12.dp))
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

    state.updateDownload?.let { dl ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Updating to ${dl.versionTag}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (dl.progress > 0f) {
                        LinearProgressIndicator(
                            progress = { dl.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(dl.status, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {},
        )
    }

    if (showSettings) {
        SettingsDialog(
            current = state.settings,
            isCheckingUpdate = state.isCheckingUpdate,
            onDismiss = { showSettings = false },
            onCheckUpdate = onCheckAppUpdate,
            onSave = {
                showSettings = false
                onSaveSettings(it)
            },
        )
    }
}

@Composable
private fun FlashTabContent(
    state: FlasherUiState,
    onRefreshUsb: () -> Unit,
    onBackToLatest: () -> Unit,
    onFlashUsb: (ArtifactInfo, ConnectedBootloader) -> Unit,
    onFlashSaf: (ArtifactInfo) -> Unit,
) {
    UsbBootloaderBanner(bootloader = state.bootloader, onRefresh = onRefreshUsb)

    val manifest = state.manifest
    if (manifest != null) {
        BuildHeroCard(
            manifest = manifest,
            isRollback = state.isViewingRollback,
            onBackToLatest = onBackToLatest,
        )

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
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("No firmware synced yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Press P in Doom Emacs (or run scripts/zmk-build.sh both --publish), then tap the refresh icon above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    state: FlasherUiState,
    onSelectRelease: (BuildReleaseSummary) -> Unit,
    onSelectCached: (FirmwareManifest) -> Unit,
) {
    if (state.history.isEmpty() && state.cachedManifestsByTag.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("No build history yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Every time you publish from Emacs (P), a versioned build appears here so you can roll back anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    Text(
        text = "Tap any past build to load it for rollback.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )

    if (state.history.isNotEmpty()) {
        for (rel in state.history) {
            val cachedManifest = state.cachedManifestsByTag[rel.tag]
            val isSelected = state.selectedTag == rel.tag
            val leftOnBoard = cachedManifest?.artifacts?.get("left")?.sha256
                ?.equals(state.flashedShas["left"], ignoreCase = true) == true
            val rightOnBoard = cachedManifest?.artifacts?.get("right")?.sha256
                ?.equals(state.flashedShas["right"], ignoreCase = true) == true

            HistoryReleaseCard(
                title = cachedManifest?.displayTitle ?: rel.title,
                subtitle = "${formatRelativeTime(cachedManifest?.builtAt ?: rel.publishedAt)} · ${formatExactTime(cachedManifest?.builtAt ?: rel.publishedAt)}",
                changes = cachedManifest?.changes.orEmpty(),
                isLatest = rel.isLatest,
                isSelected = isSelected,
                onLeft = leftOnBoard,
                onRight = rightOnBoard,
                onClick = { onSelectRelease(rel) },
            )
        }
    } else {
        val list = state.cachedManifestsByTag.values.sortedByDescending { it.builtAt }
        list.forEachIndexed { idx, m ->
            val leftOnBoard = m.artifacts["left"]?.sha256?.equals(state.flashedShas["left"], ignoreCase = true) == true
            val rightOnBoard = m.artifacts["right"]?.sha256?.equals(state.flashedShas["right"], ignoreCase = true) == true
            HistoryReleaseCard(
                title = m.displayTitle,
                subtitle = "${formatRelativeTime(m.builtAt)} · ${formatExactTime(m.builtAt)} (cached offline)",
                changes = m.changes,
                isLatest = idx == 0,
                isSelected = state.selectedTag == m.buildId,
                onLeft = leftOnBoard,
                onRight = rightOnBoard,
                onClick = { onSelectCached(m) },
            )
        }
    }
}

@Composable
private fun HistoryReleaseCard(
    title: String,
    subtitle: String,
    changes: List<String>,
    isLatest: Boolean,
    isSelected: Boolean,
    onLeft: Boolean,
    onRight: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLatest) {
                    PillBadge("Latest", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
                if (isSelected) {
                    PillBadge("Active", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onLeft || onRight) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onLeft) PillBadge("On Left", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    if (onRight) PillBadge("On Right", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            if (changes.isNotEmpty()) {
                Text(
                    text = changes.take(2).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AppUpdateCard(
    update: AppUpdateInfo,
    downloading: Boolean,
    onUpdate: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ZmkIcons.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App update ${update.versionTag}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Current: v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            Button(
                onClick = onUpdate,
                enabled = !downloading,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("Update", maxLines = 1)
            }
        }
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
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
            TextButton(onClick = onDismiss) { Text("OK", color = fg, maxLines = 1) }
        }
    }
}

@Composable
private fun UsbBootloaderBanner(bootloader: ConnectedBootloader?, onRefresh: () -> Unit) {
    val connected = bootloader != null
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (connected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (connected) "Bootloader connected" else "Waiting for keyboard",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bootloader?.displayName ?: "Plug a Sofle half via USB-C and double-tap reset",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            TextButton(onClick = onRefresh) {
                Text("Scan", maxLines = 1)
            }
        }
    }
}

@Composable
private fun BuildHeroCard(
    manifest: FirmwareManifest,
    isRollback: Boolean,
    onBackToLatest: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRollback) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = manifest.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (isRollback) {
                    PillBadge("Rollback", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                } else {
                    PillBadge("Latest", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            Text(
                text = "Built ${formatRelativeTime(manifest.builtAt)} · ${formatExactTime(manifest.builtAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (manifest.changes.isNotEmpty()) {
                var expanded by remember(manifest.buildId) { mutableStateOf(false) }
                val visible = if (expanded) manifest.changes else manifest.changes.take(3)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (line in visible) {
                        ChangeItemRow(line)
                    }
                    if (manifest.changes.size > 3) {
                        Text(
                            text = if (expanded) "Show fewer changes" else "+${manifest.changes.size - 3} more changes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { expanded = !expanded }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }

            if (isRollback) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onBackToLatest, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Switch back to latest", maxLines = 1)
                    }
                }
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
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${artifact.file} · ${artifact.size / 1024} KB",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PillBadge(
                    text = if (isFlashed) "Flashed" else if (isCached) "Ready" else "Pending",
                    bg = if (isFlashed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    fg = if (isFlashed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { bootloader?.let(onFlashUsb) },
                    enabled = isCached && bootloader != null,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(ZmkIcons.Usb, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Flash USB", maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = onFlashSaf,
                    enabled = isCached,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(ZmkIcons.Folder, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Via Drive", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun ChangeItemRow(raw: String) {
    val parts = raw.split(" · ", limit = 2)
    val badge = if (parts.size == 2) parts[0].trim() else null
    val detail = if (parts.size == 2) parts[1].trim() else raw.trim()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (badge != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    maxLines = 1,
                )
            }
        }
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PillBadge(text: String, bg: Color, fg: Color) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingsDialog(
    current: RepoSettings,
    isCheckingUpdate: Boolean,
    onDismiss: () -> Unit,
    onCheckUpdate: () -> Unit,
    onSave: (RepoSettings) -> Unit,
) {
    var repo by remember { mutableStateOf(current.repoSlug) }
    var tag by remember { mutableStateOf(current.releaseTag) }
    var token by remember { mutableStateOf(current.githubToken) }
    var mode by remember { mutableStateOf(current.themeMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    for (m in ThemeMode.entries) {
                        val active = mode == m
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { mode = m },
                        ) {
                            Text(
                                text = m.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = repo,
                    onValueChange = { repo = it },
                    label = { Text("Firmware repo") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Fallback release tag") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("GitHub token (optional)") },
                    singleLine = true,
                )

                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ZMK Flasher v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCheckUpdate, enabled = !isCheckingUpdate) {
                        Text(if (isCheckingUpdate) "Checking..." else "Check update", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(RepoSettings(repo, tag, token, mode)) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatExactTime(iso: String): String = runCatching {
    val instant = Instant.parse(iso)
    DateTimeFormatter.ofPattern("MMM d, HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(instant)
}.getOrDefault(iso)

private fun formatRelativeTime(iso: String): String = runCatching {
    val instant = Instant.parse(iso)
    val mins = Duration.between(instant, Instant.now()).toMinutes()
    when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m ago"
        mins < 60 * 24 -> "${mins / 60}h ago"
        else -> "${mins / (60 * 24)}d ago"
    }
}.getOrDefault("")
