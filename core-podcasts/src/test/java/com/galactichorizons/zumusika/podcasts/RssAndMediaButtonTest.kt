package com.galactichorizons.zumusika.podcasts

import com.galactichorizons.zumusika.podcasts.network.RssFeedParser
import com.galactichorizons.zumusika.podcasts.playback.MediaEvent
import com.galactichorizons.zumusika.podcasts.playback.MediaEventQueue
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RssAndMediaButtonTest {

    @Test
    fun parseDurationMs_supportsAllFormats() {
        assertEquals(90_000L, RssFeedParser.parseDurationMs("90"))
        assertEquals(185_000L, RssFeedParser.parseDurationMs("03:05"))
        assertEquals(3_723_000L, RssFeedParser.parseDurationMs("1:02:03"))
        assertEquals(0L, RssFeedParser.parseDurationMs(""))
    }

    @Test
    fun stripHtml_removesTagsAndDecodesEntities() {
        val html = "<p>Hello <b>world</b> &amp; friends!<br/>Line 2</p>"
        val clean = RssFeedParser.stripHtml(html)
        assertTrue(clean.contains("Hello world & friends!"))
        assertTrue(clean.contains("Line 2"))
        assertTrue(!clean.contains("<p>"))
    }

    @Test
    fun stableUuid_isDeterministicAndUnique() {
        val a1 = RssFeedParser.stableUuid("https://example.com/feed.xml")
        val a2 = RssFeedParser.stableUuid("https://example.com/feed.xml")
        val b = RssFeedParser.stableUuid("https://example.com/other.xml")
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
    }

    @Test
    fun mediaEventQueue_firesImmediatePlayAndSuppressesRedundantSingleTap() = runTest {
        var now = 1_000L
        val queue = MediaEventQueue(scopeProvider = { this }, elapsedRealtime = { now })
        var immediatePlayCount = 0

        // When paused, immediate single-tap handler executes synchronously and returns null
        // so playPause isn't toggled back OFF after the multi-tap window closes!
        val result = queue.consumeEvent(MediaEvent.SingleTap) {
            immediatePlayCount++
            true
        }
        assertEquals(1, immediatePlayCount)
        assertNull(result)
    }

    @Test
    fun mediaEventQueue_ignoresSpuriousPlayAfterMultiTap() = runTest {
        var now = 5_000L
        val queue = MediaEventQueue(scopeProvider = { this }, elapsedRealtime = { now })
        val doubleTap = queue.consumeEvent(MediaEvent.DoubleTap)
        assertEquals(MediaEvent.DoubleTap, doubleTap)

        // Pixel Buds sometimes emit KEYCODE_MEDIA_PLAY within 250ms of NEXT
        now += 100L
        var immediateCalled = false
        val spurious = queue.consumeEvent(MediaEvent.SingleTap) {
            immediateCalled = true
            true
        }
        assertNull(spurious)
        assertEquals(false, immediateCalled)
    }
}
