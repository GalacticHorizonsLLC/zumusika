package com.galactichorizons.zumusika.music.artwork

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class AlbumArtworkEmbedderTest {

    @Test
    fun embedApicIntoMp3_withoutExistingTag_prependsValidId3v23AndPreservesAudio() {
        val audioPayload = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64, 1, 2, 3, 4)
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 8, 7, 6)

        val out = AlbumArtworkEmbedder.embedApicIntoMp3Bytes(audioPayload, fakeJpeg, "image/jpeg")
        assertNotNull(out)
        out!!
        assertEquals('I'.code.toByte(), out[0])
        assertEquals('D'.code.toByte(), out[1])
        assertEquals('3'.code.toByte(), out[2])
        assertEquals(3.toByte(), out[3])

        val tagSize = ((out[6].toInt() and 0x7F) shl 21) or
            ((out[7].toInt() and 0x7F) shl 14) or
            ((out[8].toInt() and 0x7F) shl 7) or
            (out[9].toInt() and 0x7F)
        assertEquals("APIC", String(out, 10, 4, StandardCharsets.ISO_8859_1))
        assertArrayEquals(audioPayload, out.copyOfRange(10 + tagSize, out.size))
    }

    @Test
    fun embedApicIntoMp3_withExistingTitleAndOldApic_replacesApicAndKeepsTitle() {
        val titleText = "Hello"
        val titlePayload = byteArrayOf(0) + titleText.toByteArray(StandardCharsets.ISO_8859_1)
        val oldApicPayload = byteArrayOf(0) + "image/jpeg\u0000".toByteArray(StandardCharsets.ISO_8859_1) + byteArrayOf(3, 0, 1, 2)
        val body = ByteArrayOutputStream().apply {
            write("TIT2".toByteArray())
            write(byteArrayOf(0, 0, 0, titlePayload.size.toByte(), 0, 0))
            write(titlePayload)
            write("APIC".toByteArray())
            write(byteArrayOf(0, 0, 0, oldApicPayload.size.toByte(), 0, 0))
            write(oldApicPayload)
        }.toByteArray()
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x11, 0x22)
        val src = ByteArrayOutputStream().apply {
            write("ID3".toByteArray())
            write(byteArrayOf(3, 0, 0, 0, 0, 0, body.size.toByte()))
            write(body)
            write(audio)
        }.toByteArray()

        val newImg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 5, 6, 7, 8, 9)
        val out = AlbumArtworkEmbedder.embedApicIntoMp3Bytes(src, newImg, "image/jpeg")!!
        val outStr = String(out, StandardCharsets.ISO_8859_1)
        assertTrue(outStr.contains("TIT2"))
        assertTrue(outStr.contains("Hello"))
        assertTrue(outStr.contains("APIC"))
        // Should contain exactly one APIC frame
        assertEquals(1, Regex("APIC").findAll(outStr).count())
        // Audio bytes untouched at end
        assertArrayEquals(audio, out.copyOfRange(out.size - audio.size, out.size))
    }

    @Test
    fun embedPictureIntoFlac_replacesOldPictureAndSetsLastBlockFlag() {
        val streamInfo = ByteArray(34) { 1 }
        val audio = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x42, 0x43)
        val src = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            // STREAMINFO marked as last block (0x80 | 0)
            write(byteArrayOf(0x80.toByte(), 0, 0, 34))
            write(streamInfo)
            write(audio)
        }.toByteArray()

        val img = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4)
        val out = AlbumArtworkEmbedder.embedPictureIntoFlacBytes(src, img, "image/jpeg")!!
        assertEquals("fLaC", String(out, 0, 4, StandardCharsets.US_ASCII))
        // First block should now NOT have last flag (type 0)
        assertEquals(0, out[4].toInt() and 0xFF)
        // Second block starts at 4 + 4 + 34 = 42, should be PICTURE (type 6) with last flag (0x86)
        assertEquals(0x86, out[42].toInt() and 0xFF)
        // Audio bytes intact at the end
        assertArrayEquals(audio, out.copyOfRange(out.size - audio.size, out.size))
    }

    @Test
    fun stripApicFromMp3_removesApicAndKeepsTitleAndAudio() {
        val titleText = "Track"
        val titlePayload = byteArrayOf(0) + titleText.toByteArray(StandardCharsets.ISO_8859_1)
        val apicPayload = byteArrayOf(0) + "image/jpeg\u0000".toByteArray(StandardCharsets.ISO_8859_1) + byteArrayOf(3, 0, 1, 2, 3)
        val body = ByteArrayOutputStream().apply {
            write("TIT2".toByteArray())
            write(byteArrayOf(0, 0, 0, titlePayload.size.toByte(), 0, 0))
            write(titlePayload)
            write("APIC".toByteArray())
            write(byteArrayOf(0, 0, 0, apicPayload.size.toByte(), 0, 0))
            write(apicPayload)
        }.toByteArray()
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x55, 0x66)
        val src = ByteArrayOutputStream().apply {
            write("ID3".toByteArray())
            write(byteArrayOf(3, 0, 0, 0, 0, 0, body.size.toByte()))
            write(body)
            write(audio)
        }.toByteArray()

        val stripped = AlbumArtworkEmbedder.stripApicFromMp3Bytes(src)!!
        val outStr = String(stripped, StandardCharsets.ISO_8859_1)
        assertTrue(outStr.contains("TIT2"))
        assertTrue(outStr.contains("Track"))
        assertEquals(0, Regex("APIC").findAll(outStr).count())
        assertArrayEquals(audio, stripped.copyOfRange(stripped.size - audio.size, stripped.size))
    }

    @Test
    fun stripPictureFromFlac_removesPictureAndRestoresLastFlagOnStreamInfo() {
        val streamInfo = ByteArray(34) { 2 }
        val audio = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x77, 0x88.toByte())
        val base = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(0x80.toByte(), 0, 0, 34))
            write(streamInfo)
            write(audio)
        }.toByteArray()
        val withPic = AlbumArtworkEmbedder.embedPictureIntoFlacBytes(base, byteArrayOf(1, 2, 3, 4), "image/jpeg")!!

        val stripped = AlbumArtworkEmbedder.stripPictureFromFlacBytes(withPic)!!
        assertEquals(0x80, stripped[4].toInt() and 0xFF) // STREAMINFO is last again
        assertArrayEquals(audio, stripped.copyOfRange(stripped.size - audio.size, stripped.size))
    }
}
