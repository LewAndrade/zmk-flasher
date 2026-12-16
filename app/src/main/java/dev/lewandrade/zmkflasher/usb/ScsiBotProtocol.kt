package dev.lewandrade.zmkflasher.usb

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ScsiCsw(
    val tag: Int,
    val dataResidue: Int,
    val status: Int,
) {
    val isSuccess: Boolean get() = status == 0
}

/**
 * USB Mass Storage Bulk-Only Transport (BOT) CBW/CSW builder & parser for
 * streaming UF2 blocks directly to Adafruit nRF52 / nice!nano ghostfat.
 */
object ScsiBotProtocol {
    const val CBW_SIZE = 31
    const val CSW_SIZE = 13
    const val CBW_SIGNATURE = 0x43425355 // "USBC"
    const val CSW_SIGNATURE = 0x53425355 // "USBS"

    const val DIR_OUT: Byte = 0x00
    const val DIR_IN: Byte = 0x80.toByte()

    fun buildCbw(
        tag: Int,
        transferLength: Int,
        direction: Byte,
        lun: Byte,
        cdb: ByteArray,
    ): ByteArray {
        require(cdb.size in 1..16) { "CDB size must be 1..16" }
        val buf = ByteBuffer.allocate(CBW_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(CBW_SIGNATURE)
        buf.putInt(tag)
        buf.putInt(transferLength)
        buf.put(direction)
        buf.put(lun)
        buf.put(cdb.size.toByte())
        buf.put(cdb)
        return buf.array()
    }

    fun buildTestUnitReady(tag: Int): ByteArray =
        buildCbw(tag, 0, DIR_OUT, 0, byteArrayOf(0x00, 0, 0, 0, 0, 0))

    fun buildInquiry(tag: Int, allocLength: Int = 36): ByteArray =
        buildCbw(
            tag = tag,
            transferLength = allocLength,
            direction = DIR_IN,
            lun = 0,
            cdb = byteArrayOf(0x12, 0x00, 0x00, 0x00, allocLength.toByte(), 0x00),
        )

    fun buildRead10(tag: Int, lba: Int, blockCount: Int, blockSize: Int = 512): ByteArray {
        val cdb = ByteBuffer.allocate(10).order(ByteOrder.BIG_ENDIAN).apply {
            put(0x28.toByte())
            put(0x00)
            putInt(lba)
            put(0x00)
            putShort(blockCount.toShort())
            put(0x00)
        }.array()
        return buildCbw(tag, blockCount * blockSize, DIR_IN, 0, cdb)
    }

    fun buildWrite10(tag: Int, lba: Int, blockCount: Int, blockSize: Int = 512): ByteArray {
        val cdb = ByteBuffer.allocate(10).order(ByteOrder.BIG_ENDIAN).apply {
            put(0x2A.toByte())
            put(0x00)
            putInt(lba)
            put(0x00)
            putShort(blockCount.toShort())
            put(0x00)
        }.array()
        return buildCbw(tag, blockCount * blockSize, DIR_OUT, 0, cdb)
    }

    fun parseCsw(bytes: ByteArray, length: Int = bytes.size): ScsiCsw? {
        if (length < CSW_SIZE) return null
        val buf = ByteBuffer.wrap(bytes, 0, CSW_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != CSW_SIGNATURE) return null
        return ScsiCsw(
            tag = buf.getInt(4),
            dataResidue = buf.getInt(8),
            status = bytes[12].toInt() and 0xFF,
        )
    }

    fun parseInquiryStrings(inquiryData: ByteArray): Pair<String, String> {
        if (inquiryData.size < 32) return "" to ""
        val vendor = String(inquiryData, 8, 8, Charsets.US_ASCII).trim()
        val product = String(inquiryData, 16, 16, Charsets.US_ASCII).trim()
        return vendor to product
    }

    fun isLikelyUf2Bootloader(vendor: String, product: String, bpbSector: ByteArray?): Boolean {
        val combined = "$vendor $product".uppercase()
        val keywords = listOf("UF2", "NICENANO", "ADAFRUIT", "NRF", "BOOT", "FEATHER", "XIAO", "SEEED")
        if (keywords.any { combined.contains(it) }) return true
        if (bpbSector != null && bpbSector.size >= 62) {
            // FAT16 volume label lives at offset 43 (11 bytes) in sector 0.
            val label = String(bpbSector, 43, 11, Charsets.US_ASCII).uppercase()
            if (keywords.any { label.contains(it) }) return true
        }
        return false
    }
}
