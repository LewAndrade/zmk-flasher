package dev.lewandrade.zmkflasher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import dev.lewandrade.zmkflasher.ui.EverforestTheme
import dev.lewandrade.zmkflasher.ui.FlasherScreen
import dev.lewandrade.zmkflasher.ui.FlasherViewModel
import dev.lewandrade.zmkflasher.ui.isEverforestDark
import dev.lewandrade.zmkflasher.usb.ConnectedBootloader
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: FlasherViewModel by viewModels()
    private lateinit var usbManager: UsbManager

    private val openDriveTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val artifact = viewModel.pendingSafArtifact
        viewModel.pendingSafArtifact = null
        if (uri != null && artifact != null) {
            viewModel.flashViaSaf(artifact, uri)
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> viewModel.refreshUsb()

                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val pendingArtifact = viewModel.pendingUsbArtifact
                    viewModel.pendingUsbArtifact = null
                    viewModel.refreshUsb()
                    val bootloader = viewModel.state.value.bootloader
                    if (granted && pendingArtifact != null && bootloader != null) {
                        viewModel.flashViaUsb(pendingArtifact, bootloader)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager

        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(ACTION_USB_PERMISSION)
        }
        ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        setContent {
            val state by viewModel.state.collectAsState()
            val dark = isEverforestDark(state.settings.themeMode)

            SideEffect {
                val barStyle = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            EverforestTheme(darkTheme = dark) {
                FlasherScreen(
                    state = state,
                    onSync = { viewModel.syncLatest() },
                    onRefreshUsb = { viewModel.refreshUsb() },
                    onCycleTheme = { viewModel.cycleThemeMode() },
                    onFlashUsb = { artifact, target -> requestOrFlashUsb(artifact, target) },
                    onFlashSaf = { artifact ->
                        viewModel.pendingSafArtifact = artifact
                        openDriveTree.launch(null)
                    },
                    onSelectRelease = { rel, done -> viewModel.selectHistoryRelease(rel, done) },
                    onSelectCached = { m, done -> viewModel.selectCachedBuild(m, done) },
                    onSaveSettings = { viewModel.saveSettings(it) },
                    onCheckAppUpdate = { viewModel.checkForAppUpdate(silent = false) },
                    onInstallAppUpdate = { update ->
                        viewModel.downloadUpdate(update) { apkFile -> launchApkInstaller(apkFile) }
                    },
                    onDismissBanner = { viewModel.clearBanner() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.refreshUsb()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshUsb()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbReceiver) }
        super.onDestroy()
    }

    private fun launchApkInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun requestOrFlashUsb(
        artifact: dev.lewandrade.zmkflasher.data.ArtifactInfo,
        target: ConnectedBootloader,
    ) {
        if (viewModel.hasUsbPermission(target)) {
            viewModel.flashViaUsb(artifact, target)
            return
        }
        viewModel.pendingUsbArtifact = artifact
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(
            this,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(packageName),
            flags,
        )
        usbManager.requestPermission(target.device, pi)
    }

    companion object {
        private const val ACTION_USB_PERMISSION = "dev.lewandrade.zmkflasher.USB_PERMISSION"
    }
}
