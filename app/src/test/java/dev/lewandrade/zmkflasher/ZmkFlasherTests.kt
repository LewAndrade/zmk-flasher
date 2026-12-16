package dev.lewandrade.zmkflasher

import dev.lewandrade.zmkflasher.data.FirmwareManifest
import dev.lewandrade.zmkflasher.usb.ScsiBotProtocol
import dev.lewandrade.zmkflasher.usb.Uf2Validator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ZmkFlasherTests {

    @Test
    fun parsesManifestJson() {
        val json = """
            {
              "version": 1,
              "built_at": "2026-12-16T12:00:00Z",
              "board": "nice_nano//zmk",
              "git": {
                "sha": "33635c5",
                "branch": "master",
                "dirty": true,
                "message": "Enable macOS scroll"
              },
              "artifacts": {
                "left": {
                  "file": "sofle_left.uf2",
                  "sha256": "abc123",
                  "size": 474112,
                  "built_at": "2026-12-16T12:00:00Z"
                },
                "right": {
                  "file": "sofle_right.uf2",
                  "sha256": "def456",
                  "size": 383488,
                  "built_at": "2026-12-16T12:00:00Z"
                }
              }
            }
        """.trimIndent()

        val manifest = FirmwareManifest.parse(json)
        assertEquals("nice_nano//zmk", manifest.board)
        assertEquals("33635c5", manifest.git.sha)
        assertTrue(manifest.git.dirty)
        assertEquals(2, manifest.artifacts.size)
        assertEquals("sofle_left.uf2", manifest.artifacts["left"]?.file)
        assertEquals(383488L, manifest.artifacts["right"]?.size)
    }

    @Test
    fun validatesValidAndInvalidUf2Blocks() {
        val block = ByteArray(Uf2Validator.BLOCK_SIZE)
        val bb = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(0, Uf2Validator.MAGIC_START_0)
        bb.putInt(4, Uf2Validator.MAGIC_START_1)
        bb.putInt(508, Uf2Validator.MAGIC_END)

        val valid = Uf2Validator.validate(block + block)
        assertTrue(valid.isValid)
        assertEquals(2, valid.blockCount)

        val corrupt = block.copyOf()
        corrupt[0] = 0
        assertFalse(Uf2Validator.validate(corrupt).isValid)
        assertFalse(Uf2Validator.validate(ByteArray(100)).isValid)
    }

    @Test
    fun buildsScsiWrite10AndParsesCsw() {
        val cbw = ScsiBotProtocol.buildWrite10(tag = 42, lba = 256, blockCount = 1)
        assertEquals(ScsiBotProtocol.CBW_SIZE, cbw.size)
        val le = ByteBuffer.wrap(cbw).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(ScsiBotProtocol.CBW_SIGNATURE, le.getInt(0))
        assertEquals(42, le.getInt(4))
        assertEquals(512, le.getInt(8))
        assertEquals(0x2A.toByte(), cbw[15]) // SCSI WRITE(10)
        val lbaBe = ByteBuffer.wrap(cbw, 17, 4).order(ByteOrder.BIG_ENDIAN).int
        assertEquals(256, lbaBe)

        val cswBytes = ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(ScsiBotProtocol.CSW_SIGNATURE)
            putInt(42)
            putInt(0)
            put(0)
        }.array()
        val csw = ScsiBotProtocol.parseCsw(cswBytes)
        assertNotNull(csw)
        assertTrue(csw!!.isSuccess)
        assertEquals(42, csw.tag)
    }

    @Test
    fun detectsNiceNanoUf2BootloaderSafetyCheck() {
        assertTrue(ScsiBotProtocol.isLikelyUf2Bootloader("Adafruit", "nRF UF2", null))
        assertFalse(ScsiBotProtocol.isLikelyUf2Bootloader("SanDisk", "Ultra USB 3.0", ByteArray(512)))

        val bpb = ByteArray(512)
        "NICENANO   ".toByteArray(Charsets.US_ASCII).copyInto(bpb, destinationOffset = 43)
        assertTrue(ScsiBotProtocol.isLikelyUf2Bootloader("Generic", "Storage", bpb))
    }
}
