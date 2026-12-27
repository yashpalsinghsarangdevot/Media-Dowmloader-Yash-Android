package com.mdownloader.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueItemTest {

    @Test
    fun `QueueItem preserves pipe characters in title and all download metadata`() {
        val item = QueueItem(
            url = "https://youtu.be/abc123",
            title = "Artist | Official Music Video | 4K UHD",
            category = "Video (Full)",
            formatSelector = "313+bestaudio[ext=m4a]/313+bestaudio/313/best",
            selectedHeight = 2160,
            audioBitrate = 320,
            enableTrimming = true,
            startTime = "00:00:15",
            endTime = "00:01:30",
            playlistMode = false,
            downloadThumbnail = true,
            speedLimitKB = 1024
        )

        assertEquals("Artist | Official Music Video | 4K UHD", item.title)
        assertEquals("313+bestaudio[ext=m4a]/313+bestaudio/313/best", item.formatSelector)
        assertEquals(2160, item.selectedHeight)
        assertEquals(320, item.audioBitrate)
        assertTrue(item.enableTrimming)
        assertEquals("00:00:15", item.startTime)
        assertEquals("00:01:30", item.endTime)
        assertTrue(item.downloadThumbnail)
        assertEquals(1024, item.speedLimitKB)
    }

    @Test
    fun `LinkAnalyzerState uses structured QueueItem list`() {
        val state = LinkAnalyzerState()
        val item = QueueItem(
            url = "https://example.com/v",
            title = "Title | Pipe",
            category = "Audio Only (MP3)",
            formatSelector = "bestaudio/best",
            selectedHeight = 0,
            audioBitrate = 320,
            enableTrimming = false,
            startTime = "00:00:00",
            endTime = "00:03:00",
            playlistMode = false,
            downloadThumbnail = false,
            speedLimitKB = 0
        )
        val updated = state.copy(downloadQueue = state.downloadQueue + item)
        assertEquals(1, updated.downloadQueue.size)
        assertEquals("Title | Pipe", updated.downloadQueue.first().title)
    }
}
