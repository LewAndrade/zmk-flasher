package dev.lewandrade.zmkflasher.usb

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Fallback flasher using Android Storage Access Framework (SAF).
 * Works on Samsung One UI when the OS automatically mounts NICENANO as a USB drive.
 */
object SafUf2Flasher {
    suspend fun flashToTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        uf2Bytes: ByteArray,
        onProgress: (writtenBlocks: Int, totalBlocks: Int, status: String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val validation = Uf2Validator.validate(uf2Bytes)
        require(validation.isValid) { "Invalid UF2 file: ${validation.error}" }
        val totalBlocks = validation.blockCount

        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Could not access selected folder.")

        val hasInfoUf2 = root.findFile("INFO_UF2.TXT") != null ||
            root.listFiles().any { it.name.equals("INFO_UF2.TXT", ignoreCase = true) }
        require(hasInfoUf2) {
            "INFO_UF2.TXT not found in '${root.name}'. Select the NICENANO bootloader drive."
        }

        onProgress(0, totalBlocks, "Creating $fileName on ${root.name ?: "NICENANO"}...")
        root.findFile(fileName)?.delete()
        val dest = root.createFile("application/octet-stream", fileName)
            ?: error("Could not create $fileName on the bootloader drive.")

        var written = 0
        try {
            context.contentResolver.openOutputStream(dest.uri, "w")?.use { out ->
                val chunk = 4096
                var offset = 0
                while (offset < uf2Bytes.size) {
                    val count = minOf(chunk, uf2Bytes.size - offset)
                    out.write(uf2Bytes, offset, count)
                    offset += count
                    written = offset / Uf2Validator.BLOCK_SIZE
                    onProgress(written, totalBlocks, "Copying block $written / $totalBlocks...")
                }
                runCatching { out.flush() }
            } ?: error("Could not open output stream on bootloader drive.")
        } catch (e: IOException) {
            // nice!nano immediately reboots and disconnects USB right after the last UF2 block!
            if (written < totalBlocks - 2) {
                throw e
            }
        }
        onProgress(totalBlocks, totalBlocks, "Flashed! Board is rebooting.")
    }
}
