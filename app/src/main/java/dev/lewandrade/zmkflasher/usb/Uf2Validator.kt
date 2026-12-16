package dev.lewandrade.zmkflasher.usb

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Uf2ValidationResult(
    val isValid: Boolean,
    val blockCount: Int = 0,
    val error: String? = null,
)

object Uf2Validator {
    const val BLOCK_SIZE = 512
    const val MAGIC_START_0 = 0x0A324655 // "UF2\n"
    const val MAGIC_START_1 = 0x9E5D5157.toInt()
    const val MAGIC_END = 0x0AB16F30

    fun validate(data: ByteArray): Uf2ValidationResult {
        if (data.isEmpty()) {
            return Uf2ValidationResult(false, error = "UF2 file is empty")
        }
        if (data.size % BLOCK_SIZE != 0) {
            return Uf2ValidationResult(
                false,
                error = "Size ${data.size} is not a multiple of $BLOCK_SIZE bytes",
            )
        }
        val numBlocks = data.size / BLOCK_SIZE
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numBlocks) {
            val base = i * BLOCK_SIZE
            val m0 = buf.getInt(base)
            val m1 = buf.getInt(base + 4)
            val mEnd = buf.getInt(base + 508)
            if (m0 != MAGIC_START_0 || m1 != MAGIC_START_1 || mEnd != MAGIC_END) {
                return Uf2ValidationResult(
                    false,
                    error = "Invalid UF2 magic in block $i",
                )
            }
        }
        return Uf2ValidationResult(true, blockCount = numBlocks)
    }
}
