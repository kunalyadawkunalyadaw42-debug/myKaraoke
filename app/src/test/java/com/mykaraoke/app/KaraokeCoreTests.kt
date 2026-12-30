package com.mykaraoke.app

import com.mykaraoke.app.audio.PcmRingBuffer
import com.mykaraoke.app.data.importer.YouTubeHelper
import com.mykaraoke.app.data.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class KaraokeCoreTests {

    @Test
    fun parseSyncedLrc_handlesTimestampsAndMultiTagLines() {
        val raw = """
            [ti:Test Song]
            [offset:500]
            [00:10.50]First line
            [00:25.00][01:15.25]Chorus line
        """.trimIndent()

        val parsed = LrcParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(500L, parsed.offsetMs)
        assertEquals(3, parsed.lines.size)
        assertEquals(10_500L, parsed.lines[0].timeMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(25_000L, parsed.lines[1].timeMs)
        assertEquals("Chorus line", parsed.lines[1].text)
        assertEquals(75_250L, parsed.lines[2].timeMs)
    }

    @Test
    fun findActiveLineIndex_binarySearchMatchesCorrectLine() {
        val parsed = LrcParser.parse(
            """
            [00:05.00]Line 1
            [00:10.00]Line 2
            [00:20.00]Line 3
            """.trimIndent()
        )
        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 3_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 9_999L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 15_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 25_000L))
    }

    @Test
    fun parsePlainLyrics_fallsBackGracefully() {
        val parsed = LrcParser.parse("Hello world\nSecond line")
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals("Hello world", parsed.lines[0].text)
    }

    @Test
    fun extractVideoId_supportsStandardShortsAndBareIds() {
        assertEquals("dQw4w9WgXcQ", YouTubeHelper.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeHelper.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=12"))
        assertEquals("dQw4w9WgXcQ", YouTubeHelper.extractVideoId("https://youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeHelper.extractVideoId("dQw4w9WgXcQ"))
        assertNull(YouTubeHelper.extractVideoId("bohemian rhapsody karaoke"))
    }

    @Test
    fun pcmRingBuffer_downmixesStereoToMono() {
        val ring = PcmRingBuffer(capacitySamples = 1024)
        ring.isCapturing = true

        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(1000)
        buf.putShort(3000)
        buf.putShort(-2000)
        buf.putShort(2000)
        buf.flip()

        ring.writeStereoOrMonoPcm(buf, sampleRateHz = 44100, channelCount = 2)

        val out = ShortArray(2)
        val read = ring.readInto(out, 2)
        assertEquals(2, read)
        assertEquals(2000.toShort(), out[0])
        assertEquals(0.toShort(), out[1])
    }
}
