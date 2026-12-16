package dev.lewandrade.zmkflasher.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ConnectedBootloader(
    val device: UsbDevice,
    val displayName: String,
    val usbInterface: UsbInterface,
    val inEndpoint: UsbEndpoint,
    val outEndpoint: UsbEndpoint,
)

class Uf2UsbFlasher(private val usbManager: UsbManager) {
    fun findConnectedBootloader(): ConnectedBootloader? {
        for (device in usbManager.deviceList.values) {
            val match = inspectDevice(device)
            if (match != null) return match
        }
        return null
    }

    fun inspectDevice(device: UsbDevice): ConnectedBootloader? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            val isMscBot = intf.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE &&
                intf.interfaceSubclass == 6 &&
                intf.interfaceProtocol == 0x50
            if (!isMscBot) continue

            var bulkIn: UsbEndpoint? = null
            var bulkOut: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) bulkIn = ep
                    else bulkOut = ep
                }
            }
            if (bulkIn != null && bulkOut != null) {
                val name = listOfNotNull(device.manufacturerName, device.productName)
                    .joinToString(" ")
                    .ifBlank { "USB Bootloader (${"%04X:%04X".format(device.vendorId, device.productId)})" }
                return ConnectedBootloader(device, name, intf, bulkIn, bulkOut)
            }
        }
        return null
    }

    suspend fun flash(
        target: ConnectedBootloader,
        uf2Bytes: ByteArray,
        onProgress: (writtenBlocks: Int, totalBlocks: Int, status: String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val validation = Uf2Validator.validate(uf2Bytes)
        require(validation.isValid) { "Invalid UF2 file: ${validation.error}" }
        val totalBlocks = validation.blockCount

        val conn = usbManager.openDevice(target.device)
            ?: error("Could not open USB device. Grant USB permission and retry, or use Drive (SAF) fallback.")

        try {
            if (!conn.claimInterface(target.usbInterface, true)) {
                error("Android OS holds exclusive access to the USB drive. Tap 'Flash via Drive (SAF)' instead.")
            }

            var tag = 1
            onProgress(0, totalBlocks, "Identifying bootloader...")

            // 1. SCSI INQUIRY
            val inquiryBuf = ByteArray(36)
            val inquiryCsw = scsiCommand(
                conn, target, ScsiBotProtocol.buildInquiry(tag++, 36), inquiryBuf, read = true
            )
            val (vendor, product) = if (inquiryCsw?.isSuccess == true) {
                ScsiBotProtocol.parseInquiryStrings(inquiryBuf)
            } else {
                "" to ""
            }

            // 2. Read sector 0 (FAT BPB) for UF2 volume label safety verification
            val bpb = ByteArray(512)
            val bpbCsw = scsiCommand(
                conn, target, ScsiBotProtocol.buildRead10(tag++, lba = 0, blockCount = 1), bpb, read = true
            )
            val verified = ScsiBotProtocol.isLikelyUf2Bootloader(
                vendor, product, if (bpbCsw?.isSuccess == true) bpb else null
            )
            require(verified) {
                "Safety check failed: '$vendor $product' does not look like a UF2 bootloader. Refusing to write."
            }

            // 3. Stream UF2 blocks directly via SCSI WRITE(10).
            // Adafruit nRF52 ghostfat inspects every 512-byte sector for UF2 magic headers.
            val startLba = 256
            val blockBuf = ByteArray(Uf2Validator.BLOCK_SIZE)
            for (i in 0 until totalBlocks) {
                System.arraycopy(uf2Bytes, i * Uf2Validator.BLOCK_SIZE, blockBuf, 0, Uf2Validator.BLOCK_SIZE)
                val cbw = ScsiBotProtocol.buildWrite10(tag++, lba = startLba + i, blockCount = 1)
                val isLast = (i == totalBlocks - 1)
                val csw = scsiCommand(conn, target, cbw, blockBuf, read = false, allowRebootDisconnect = isLast)
                if (!isLast && (csw == null || !csw.isSuccess)) {
                    error("USB write failed at block ${i + 1}/$totalBlocks (status=${csw?.status}). Try Drive (SAF) fallback.")
                }
                if (i % 16 == 0 || isLast) {
                    onProgress(i + 1, totalBlocks, "Flashing block ${i + 1} / $totalBlocks...")
                }
            }
            onProgress(totalBlocks, totalBlocks, "Flashed! Board is rebooting.")
        } finally {
            runCatching { conn.releaseInterface(target.usbInterface) }
            runCatching { conn.close() }
        }
    }

    private fun scsiCommand(
        conn: UsbDeviceConnection,
        target: ConnectedBootloader,
        cbw: ByteArray,
        data: ByteArray?,
        read: Boolean,
        allowRebootDisconnect: Boolean = false,
    ): ScsiCsw? {
        val cbwRes = conn.bulkTransfer(target.outEndpoint, cbw, cbw.size, 3000)
        if (cbwRes < 0) return null

        if (data != null && data.isNotEmpty()) {
            val ep = if (read) target.inEndpoint else target.outEndpoint
            val dataRes = conn.bulkTransfer(ep, data, data.size, 5000)
            if (dataRes < 0) {
                return if (allowRebootDisconnect) ScsiCsw(0, 0, 0) else null
            }
        }

        val cswBuf = ByteArray(ScsiBotProtocol.CSW_SIZE)
        val cswRes = conn.bulkTransfer(target.inEndpoint, cswBuf, cswBuf.size, 3000)
        if (cswRes < 0) {
            return if (allowRebootDisconnect) ScsiCsw(0, 0, 0) else null
        }
        return ScsiBotProtocol.parseCsw(cswBuf, cswRes)
    }
}
