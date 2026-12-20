package com.galactichorizons.zumusika

import com.galactichorizons.zumusika.ui.components.formatBytes
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.galactichorizons.zumusika.ui.components.formatSpeed
import com.galactichorizons.zumusika.ui.screens.SHOW_NOTES_TIMESTAMP_REGEX
import com.galactichorizons.zumusika.ui.screens.parseTimestampToMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZuneFormattingTest {
    @Test
    fun formatDurationMs_handlesMinutesAndHours() {
        assertEquals("0:00", formatDurationMs(0L))
        assertEquals("3:05", formatDurationMs(185_000L))
        assertEquals("1:02:03", formatDurationMs(3_723_000L))
    }

    @Test
    fun formatSpeed_trimsTrailingZeros() {
        assertEquals("1x", formatSpeed(1.0f))
        assertEquals("1.5x", formatSpeed(1.5f))
        assertEquals("1.25x", formatSpeed(1.25f))
    }

    @Test
    fun formatBytes_formatsMbAndGb() {
        assertEquals("0 mb", formatBytes(0L))
        assertEquals("1.0 mb", formatBytes(1024L * 1024L))
        assertEquals("2.0 gb", formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun showNotesTimestampParser_extractsValidTimestamps() {
        val sample = "Intro 00:00, topic at 05:42, deep dive 00:32:15, invalid 99:99"
        val matches = SHOW_NOTES_TIMESTAMP_REGEX.findAll(sample).map { it.value }.toList()
        assertEquals(listOf("00:00", "05:42", "00:32:15"), matches)
        assertEquals(0L, parseTimestampToMs("00:00"))
        assertEquals((5 * 60 + 42) * 1000L, parseTimestampToMs("05:42"))
        assertEquals((32 * 60 + 15) * 1000L, parseTimestampToMs("00:32:15"))
        assertEquals((1 * 3600 + 2 * 60 + 3) * 1000L, parseTimestampToMs("1:02:03"))
        assertNull(parseTimestampToMs("12:99"))
    }
}
