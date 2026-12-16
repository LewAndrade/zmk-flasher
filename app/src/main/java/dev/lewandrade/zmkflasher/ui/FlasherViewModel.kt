package dev.lewandrade.zmkflasher.ui

import android.app.Application
import android.content.Context
import android.hardware.usb.UsbManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.lewandrade.zmkflasher.data.ArtifactInfo
import dev.lewandrade.zmkflasher.data.FirmwareManifest
import dev.lewandrade.zmkflasher.data.FirmwareRepository
import dev.lewandrade.zmkflasher.data.RepoSettings
import dev.lewandrade.zmkflasher.usb.ConnectedBootloader
import dev.lewandrade.zmkflasher.usb.SafUf2Flasher
import dev.lewandrade.zmkflasher.usb.Uf2UsbFlasher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FlashProgress(
    val artifactKey: String,
    val fileName: String,
    val writtenBlocks: Int,
    val totalBlocks: Int,
    val status: String,
)

data class FlasherUiState(
    val settings: RepoSettings = RepoSettings(),
    val manifest: FirmwareManifest? = null,
    val cachedKeys: Set<String> = emptySet(),
    val flashedShas: Map<String, String> = emptyMap(),
    val bootloader: ConnectedBootloader? = null,
    val isSyncing: Boolean = false,
    val syncStatus: String = "",
    val flashProgress: FlashProgress? = null,
    val message: String? = null,
    val error: String? = null,
)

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
        val cached = repo.loadCachedManifest()
        _state.update {
            it.copy(
                settings = settings,
                manifest = cached,
                cachedKeys = cached?.artifacts?.filterValues { a -> repo.isCachedAndValid(a) }?.keys.orEmpty(),
                flashedShas = loadFlashedShas(),
                bootloader = usbFlasher.findConnectedBootloader(),
            )
        }
        syncLatest()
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

    fun saveSettings(newSettings: RepoSettings) {
        repo.saveSettings(newSettings)
        _state.update { it.copy(settings = newSettings) }
        syncLatest()
    }

    fun syncLatest() {
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, syncStatus = "Checking GitHub Release...", error = null) }
            try {
                val manifest = repo.syncLatest(_state.value.settings) { status ->
                    _state.update { it.copy(syncStatus = status) }
                }
                _state.update {
                    it.copy(
                        manifest = manifest,
                        cachedKeys = manifest.artifacts.filterValues { a -> repo.isCachedAndValid(a) }.keys,
                        isSyncing = false,
                        syncStatus = "",
                        message = "Synced build ${manifest.git.sha.ifBlank { manifest.builtAt }}",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        syncStatus = "",
                        error = e.message ?: "Failed to sync build",
                    )
                }
            }
        }
    }

    fun flashViaUsb(artifact: ArtifactInfo, target: ConnectedBootloader) {
        val file = repo.cachedFileFor(artifact)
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
        val file = repo.cachedFileFor(artifact)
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
