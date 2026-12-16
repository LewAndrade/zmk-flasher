package dev.lewandrade.zmkflasher.ui

import android.app.Application
import android.content.Context
import android.hardware.usb.UsbManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.lewandrade.zmkflasher.BuildConfig
import dev.lewandrade.zmkflasher.data.AppUpdateInfo
import dev.lewandrade.zmkflasher.data.AppUpdater
import dev.lewandrade.zmkflasher.data.ArtifactInfo
import dev.lewandrade.zmkflasher.data.BuildReleaseSummary
import dev.lewandrade.zmkflasher.data.FirmwareManifest
import dev.lewandrade.zmkflasher.data.FirmwareRepository
import dev.lewandrade.zmkflasher.data.RepoSettings
import dev.lewandrade.zmkflasher.data.ThemeMode
import dev.lewandrade.zmkflasher.usb.ConnectedBootloader
import dev.lewandrade.zmkflasher.usb.SafUf2Flasher
import dev.lewandrade.zmkflasher.usb.Uf2UsbFlasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class FlashProgress(
    val artifactKey: String,
    val fileName: String,
    val writtenBlocks: Int,
    val totalBlocks: Int,
    val status: String,
)

data class UpdateDownloadState(
    val versionTag: String,
    val progress: Float,
    val status: String,
)

data class FlasherUiState(
    val settings: RepoSettings = RepoSettings(),
    val selectedTag: String? = null,
    val latestTag: String? = null,
    val manifest: FirmwareManifest? = null,
    val history: List<BuildReleaseSummary> = emptyList(),
    val cachedManifestsByTag: Map<String, FirmwareManifest> = emptyMap(),
    val cachedKeys: Set<String> = emptySet(),
    val flashedShas: Map<String, String> = emptyMap(),
    val bootloader: ConnectedBootloader? = null,
    val isSyncing: Boolean = false,
    val syncStatus: String = "",
    val flashProgress: FlashProgress? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val updateDownload: UpdateDownloadState? = null,
    val isCheckingUpdate: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val isViewingRollback: Boolean
        get() = selectedTag != null && latestTag != null && selectedTag != latestTag
}

class FlasherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = FirmwareRepository(app)
    private val usbManager = app.getSystemService(Context.USB_SERVICE) as UsbManager
    private val usbFlasher = Uf2UsbFlasher(usbManager)

    private val _state = MutableStateFlow(FlasherUiState())
    val state: StateFlow<FlasherUiState> = _state.asStateFlow()

    var pendingSafArtifact: ArtifactInfo? = null
    var pendingUsbArtifact: ArtifactInfo? = null

    init {
        val settings = repo.loadSettings()
        val selectedTag = repo.getSelectedTag()
        val cached = repo.loadCachedManifest(selectedTag)
        val cachedHistory = repo.loadCachedHistory().associateBy { it.buildId }
        _state.update {
            it.copy(
                settings = settings,
                selectedTag = selectedTag ?: cached?.buildId,
                manifest = cached,
                cachedManifestsByTag = cachedHistory,
                cachedKeys = cached?.artifacts?.filterValues { a -> repo.isCachedAndValid(a) }?.keys.orEmpty(),
                flashedShas = loadFlashedShas(),
                bootloader = usbFlasher.findConnectedBootloader(),
            )
        }
        syncLatest()
        checkForAppUpdate(silent = true)
    }

    private fun loadFlashedShas(): Map<String, String> = buildMap {
        for (key in listOf("left", "right", "reset")) {
            repo.getLastFlashedSha(key)?.let { put(key, it) }
        }
    }

    fun refreshUsb() {
        _state.update { it.copy(bootloader = usbFlasher.findConnectedBootloader()) }
    }

    fun hasUsbPermission(target: ConnectedBootloader): Boolean =
        usbManager.hasPermission(target.device)

    fun clearBanner() {
        _state.update { it.copy(message = null, error = null) }
    }

    fun cycleThemeMode() {
        val next = _state.value.settings.themeMode.next()
        setThemeMode(next)
    }

    fun setThemeMode(mode: ThemeMode) {
        val updated = _state.value.settings.copy(themeMode = mode)
        repo.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun saveSettings(newSettings: RepoSettings) {
        repo.saveSettings(newSettings)
        _state.update { it.copy(settings = newSettings) }
        syncLatest()
    }

    fun syncLatest() {
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, syncStatus = "Checking published builds...", error = null) }
            try {
                val settings = _state.value.settings
                val releases = repo.fetchReleaseHistory(settings)
                val targetRelease = releases.firstOrNull()
                val targetTag = targetRelease?.tag ?: settings.releaseTag
                val manifest = repo.syncRelease(
                    tag = targetTag,
                    assetUrls = targetRelease?.assetUrls.orEmpty(),
                    settings = settings,
                ) { status ->
                    _state.update { it.copy(syncStatus = status) }
                }
                val updatedCache = repo.loadCachedHistory().associateBy { it.buildId }
                _state.update {
                    it.copy(
                        history = releases,
                        latestTag = targetTag,
                        selectedTag = targetTag,
                        manifest = manifest,
                        cachedManifestsByTag = updatedCache,
                        cachedKeys = manifest.artifacts.filterValues { a -> repo.isCachedAndValid(a) }.keys,
                        isSyncing = false,
                        syncStatus = "",
                        message = "Synced: ${manifest.displayTitle}",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        syncStatus = "",
                        error = e.message ?: "Failed to sync builds",
                    )
                }
            }
        }
    }

    fun selectHistoryRelease(release: BuildReleaseSummary, onSelected: () -> Unit = {}) {
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, syncStatus = "Loading ${release.title}...", error = null) }
            try {
                val manifest = repo.syncRelease(
                    tag = release.tag,
                    assetUrls = release.assetUrls,
                    settings = _state.value.settings,
                ) { status ->
                    _state.update { it.copy(syncStatus = status) }
                }
                val updatedCache = repo.loadCachedHistory().associateBy { it.buildId }
                _state.update {
                    it.copy(
                        selectedTag = release.tag,
                        manifest = manifest,
                        cachedManifestsByTag = updatedCache,
                        cachedKeys = manifest.artifacts.filterValues { a -> repo.isCachedAndValid(a) }.keys,
                        isSyncing = false,
                        syncStatus = "",
                        message = if (release.isLatest) {
                            "Switched to latest build"
                        } else {
                            "Rollback ready: ${manifest.displayTitle}"
                        },
                    )
                }
                onSelected()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        syncStatus = "",
                        error = e.message ?: "Could not load ${release.tag}",
                    )
                }
            }
        }
    }

    fun selectCachedBuild(manifest: FirmwareManifest, onSelected: () -> Unit = {}) {
        repo.setSelectedTag(manifest.buildId)
        _state.update {
            it.copy(
                selectedTag = manifest.buildId,
                manifest = manifest,
                cachedKeys = manifest.artifacts.filterValues { a -> repo.isCachedAndValid(a) }.keys,
                message = "Loaded cached build: ${manifest.displayTitle}",
            )
        }
        onSelected()
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_state.value.isCheckingUpdate) return
        viewModelScope.launch {
            _state.update { it.copy(isCheckingUpdate = true) }
            try {
                val update = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                _state.update {
                    it.copy(
                        isCheckingUpdate = false,
                        availableUpdate = update,
                        message = when {
                            update != null && !silent -> "Update ${update.versionTag} available!"
                            update == null && !silent -> "ZMK Flasher v${BuildConfig.VERSION_NAME} is up to date"
                            else -> it.message
                        },
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isCheckingUpdate = false,
                        error = if (silent) it.error else (e.message ?: "Update check failed"),
                    )
                }
            }
        }
    }

    fun downloadUpdate(update: AppUpdateInfo, onApkReady: (File) -> Unit) {
        if (_state.value.updateDownload != null) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    error = null,
                    updateDownload = UpdateDownloadState(update.versionTag, 0f, "Downloading ${update.versionTag}..."),
                )
            }
            try {
                val apkFile = AppUpdater.downloadApk(getApplication(), update) { dl, total ->
                    val frac = if (total > 0) dl.toFloat() / total.toFloat() else 0f
                    val mb = dl / (1024f * 1024f)
                    val totalMb = if (total > 0) total / (1024f * 1024f) else 0f
                    val label = if (total > 0) {
                        "Downloading %.1f / %.1f MB".format(mb, totalMb)
                    } else {
                        "Downloading %.1f MB".format(mb)
                    }
                    _state.update {
                        it.copy(updateDownload = UpdateDownloadState(update.versionTag, frac, label))
                    }
                }
                _state.update { it.copy(updateDownload = null) }
                onApkReady(apkFile)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        updateDownload = null,
                        error = e.message ?: "Failed to download update",
                    )
                }
            }
        }
    }

    fun flashViaUsb(artifact: ArtifactInfo, target: ConnectedBootloader) {
        val file = repo.blobFileFor(artifact)
        if (!repo.isCachedAndValid(artifact)) {
            _state.update { it.copy(error = "${artifact.file} is not cached yet. Tap Sync first.") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    error = null,
                    message = null,
                    flashProgress = FlashProgress(artifact.key, artifact.file, 0, 1, "Starting USB flash..."),
                )
            }
            try {
                usbFlasher.flash(target, file.readBytes()) { written, total, status ->
                    _state.update {
                        it.copy(flashProgress = FlashProgress(artifact.key, artifact.file, written, total, status))
                    }
                }
                repo.setLastFlashedSha(artifact.key, artifact.sha256)
                _state.update {
                    it.copy(
                        flashProgress = null,
                        flashedShas = loadFlashedShas(),
                        bootloader = usbFlasher.findConnectedBootloader(),
                        message = "Flashed ${artifact.file} via USB!",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        flashProgress = null,
                        error = e.message ?: "USB flash failed",
                    )
                }
            }
        }
    }

    fun flashViaSaf(artifact: ArtifactInfo, treeUri: Uri) {
        val file = repo.blobFileFor(artifact)
        if (!repo.isCachedAndValid(artifact)) {
            _state.update { it.copy(error = "${artifact.file} is not cached yet. Tap Sync first.") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    error = null,
                    message = null,
                    flashProgress = FlashProgress(artifact.key, artifact.file, 0, 1, "Opening NICENANO drive..."),
                )
            }
            try {
                SafUf2Flasher.flashToTree(
                    context = getApplication(),
                    treeUri = treeUri,
                    fileName = artifact.file,
                    uf2Bytes = file.readBytes(),
                ) { written, total, status ->
                    _state.update {
                        it.copy(flashProgress = FlashProgress(artifact.key, artifact.file, written, total, status))
                    }
                }
                repo.setLastFlashedSha(artifact.key, artifact.sha256)
                _state.update {
                    it.copy(
                        flashProgress = null,
                        flashedShas = loadFlashedShas(),
                        message = "Flashed ${artifact.file} to NICENANO drive!",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        flashProgress = null,
                        error = e.message ?: "Drive flash failed",
                    )
                }
            }
        }
    }
}
