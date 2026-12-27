package com.mdownloader.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.Locale

class MediaUtilsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // --- M4: Filename Sanitization ---

    @Test
    fun `sanitizeFilename preserves Unicode and non-Latin titles`() {
        assertEquals("हिन्दी गाना - मेरा गीत", MediaUtils.sanitizeFilename("हिन्दी गाना - मेरा गीत"))
        assertEquals("日本の音楽 4K", MediaUtils.sanitizeFilename("日本の音楽 4K"))
        assertEquals("Привет мир", MediaUtils.sanitizeFilename("Привет мир"))
        assertEquals("أغنية جميلة", MediaUtils.sanitizeFilename("أغنية جميلة"))
    }

    @Test
    fun `sanitizeFilename strips illegal path chars and control chars`() {
        val raw = "My:Video/Name*?\"<>|\u0007\u0000Test"
        assertEquals("MyVideoNameTest", MediaUtils.sanitizeFilename(raw))
    }

    @Test
    fun `sanitizeFilename trims dots and spaces collapses whitespace and caps at 80 chars`() {
        assertEquals("hidden file", MediaUtils.sanitizeFilename("  ...hidden   \t  file...  "))
        val longTitle = "A".repeat(120)
        assertEquals(80, MediaUtils.sanitizeFilename(longTitle).length)
    }

    @Test
    fun `sanitizeFilename falls back to media when empty or illegal only`() {
        assertEquals("media", MediaUtils.sanitizeFilename(""))
        assertEquals("media", MediaUtils.sanitizeFilename("   "))
        assertEquals("media", MediaUtils.sanitizeFilename("..."))
        assertEquals("media", MediaUtils.sanitizeFilename("/:*?\"<>|"))
    }

    // --- H4: Shared Intent URL Extraction ---

    @Test
    fun `extractFirstUrl extracts URL from shared captions`() {
        val ytShare = "Check out this video! https://youtu.be/dQw4w9WgXcQ?si=abc123 #music"
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=abc123", MediaUtils.extractFirstUrl(ytShare))

        val igShare = "Watch (https://www.instagram.com/reel/ABC123/?igsh=xyz)."
        assertEquals("https://www.instagram.com/reel/ABC123/?igsh=xyz", MediaUtils.extractFirstUrl(igShare))

        val plain = "http://example.com/video.mp4"
        assertEquals("http://example.com/video.mp4", MediaUtils.extractFirstUrl(plain))
    }

    @Test
    fun `extractFirstUrl returns null when no URL exists`() {
        assertNull(MediaUtils.extractFirstUrl("Just some random text without links"))
        assertNull(MediaUtils.extractFirstUrl(""))
    }

    // --- H1, M1, M2, M3: Time Parsing, Formatting, Validation & Locale Safety ---

    @Test
    fun `time parsing and formatting coerce negatives and use ASCII digits under Arabic locale`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("ar", "EG"))

            assertEquals("00:00", MediaUtils.formatDuration(-42))
            assertEquals("00:00", MediaUtils.formatDuration(0))
            assertEquals("02:05", MediaUtils.formatDuration(125))
            assertEquals("01:01:05", MediaUtils.formatDuration(3665))

            assertEquals("00:00:00", MediaUtils.formatSecondsToHHMMSS(-10))
            assertEquals("01:01:05", MediaUtils.formatSecondsToHHMMSS(3665))

            assertEquals("--:--", MediaUtils.formatEta(0))
            assertEquals("--:--", MediaUtils.formatEta(-5))
            assertEquals("01:05", MediaUtils.formatEta(65))
            assertEquals("1:01:05", MediaUtils.formatEta(3665))

            assertEquals(3723, MediaUtils.parseTimeToSeconds("01:02:03"))
            assertEquals(330, MediaUtils.parseTimeToSeconds("05:30"))
            assertEquals(45, MediaUtils.parseTimeToSeconds("45"))
            assertEquals(0, MediaUtils.parseTimeToSeconds("invalid"))
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `isValidTrimRange validates end strictly greater than start`() {
        assertTrue(MediaUtils.isValidTrimRange("00:00:00", "00:00:01"))
        assertTrue(MediaUtils.isValidTrimRange("00:01:10", "00:05:00"))
        assertFalse(MediaUtils.isValidTrimRange("00:01:00", "00:01:00"))
        assertFalse(MediaUtils.isValidTrimRange("00:02:00", "00:01:00"))
        assertFalse(MediaUtils.isValidTrimRange("bad", "00:01:00"))
    }

    // --- C5: Format Selection & 4K Sorting ---

    @Test
    fun `buildQualityOptions sorts 2160p 4K webm above 1080p60 and 720p60`() {
        val formats = listOf(
            VideoFormatInfo("136", height = 720, fps = 30, abr = 0, vcodec = "avc1", acodec = "none", ext = "mp4", note = "720p"),
            VideoFormatInfo("298", height = 720, fps = 60, abr = 0, vcodec = "avc1", acodec = "none", ext = "mp4", note = "720p60"),
            VideoFormatInfo("137", height = 1080, fps = 30, abr = 0, vcodec = "avc1", acodec = "none", ext = "mp4", note = "1080p"),
            VideoFormatInfo("299", height = 1080, fps = 60, abr = 0, vcodec = "avc1", acodec = "none", ext = "mp4", note = "1080p60"),
            VideoFormatInfo("271", height = 1440, fps = 30, abr = 0, vcodec = "vp9", acodec = "none", ext = "webm", note = "1440p"),
            VideoFormatInfo("313", height = 2160, fps = 30, abr = 0, vcodec = "vp9", acodec = "none", ext = "webm", note = "2160p"),
            VideoFormatInfo("140", height = 0, fps = 0, abr = 128, vcodec = "none", acodec = "mp4a", ext = "m4a", note = "medium")
        )

        val options = MediaUtils.buildQualityOptions(formats, "Video (Full)")

        assertEquals(6, options.size)
        assertEquals(2160, options[0].height)
        assertTrue(options[0].label.contains("2160p"))
        assertEquals(
            "313+bestaudio[ext=m4a]/313+bestaudio/313/bestvideo[ext=mp4]+bestaudio[ext=m4a]/best",
            options[0].formatSelector
        )
        assertEquals(1440, options[1].height)
        assertEquals(1080, options[2].height)
        assertEquals(60, options[2].fps)
        assertEquals(1080, options[3].height)
        assertEquals(30, options[3].fps)
        assertEquals(720, options[4].height)
        assertEquals(60, options[4].fps)
    }

    @Test
    fun `buildQualityOptions for Video-Only filters video-only streams`() {
        val formats = listOf(
            VideoFormatInfo("22", height = 720, fps = 30, abr = 128, vcodec = "avc1", acodec = "mp4a", ext = "mp4", note = "720p"),
            VideoFormatInfo("137", height = 1080, fps = 30, abr = 0, vcodec = "avc1", acodec = "none", ext = "mp4", note = "1080p"),
            VideoFormatInfo("140", height = 0, fps = 0, abr = 128, vcodec = "none", acodec = "mp4a", ext = "m4a", note = "audio")
        )

        val options = MediaUtils.buildQualityOptions(formats, "Video-Only (No Sound)")

        assertEquals(1, options.size)
        assertEquals(1080, options[0].height)
        assertTrue(options[0].formatSelector.startsWith("137"))
    }

    @Test
    fun `buildQualityOptions for Audio Only returns 320 192 128 kbps MP3 presets`() {
        val options = MediaUtils.buildQualityOptions(emptyList(), "Audio Only (MP3)")

        assertEquals(3, options.size)
        assertEquals("320 kbps (Best)", options[0].label)
        assertEquals(320, options[0].abr)
        assertEquals("192 kbps (High)", options[1].label)
        assertEquals(192, options[1].abr)
        assertEquals("128 kbps (Standard)", options[2].label)
        assertEquals(128, options[2].abr)
    }

    @Test
    fun `buildPlaylistFormatSelector avoids single-video format IDs`() {
        val fullSelector = MediaUtils.buildPlaylistFormatSelector("Video (Full)", 1080)
        assertTrue(fullSelector.contains("height<=1080"))
        assertFalse(fullSelector.startsWith("313+"))

        val videoOnlySelector = MediaUtils.buildPlaylistFormatSelector("Video-Only (No Sound)", 720)
        assertEquals("bestvideo[height<=720]/bestvideo", videoOnlySelector)

        val audioSelector = MediaUtils.buildPlaylistFormatSelector("Audio Only (MP3)", 0)
        assertEquals("bestaudio/best", audioSelector)
    }

    // --- C2: Buffered Copy & Exact Byte Verification ---

    @Test
    fun `copyFileBuffered copies multi-chunk file accurately`() {
        val src = tempFolder.newFile("source.bin")
        val payload = ByteArray(200 * 1024) { (it % 251).toByte() }
        src.writeBytes(payload)
        val dst = File(tempFolder.root, "dest.bin")

        val copied = MediaUtils.copyFileBuffered(src, dst)

        assertEquals(payload.size.toLong(), copied)
        assertTrue(src.readBytes().contentEquals(dst.readBytes()))
    }

    @Test(expected = IOException::class)
    fun `copyStreamVerified throws IOException on byte count mismatch`() {
        val src = tempFolder.newFile("short.bin")
        src.writeBytes(ByteArray(1024) { 7 })
        val out = ByteArrayOutputStream()
        src.inputStream().use { input ->
            MediaUtils.copyStreamVerified(input, out, expectedBytes = 2048L)
        }
    }

    // --- C3: TimeSegmentPicker Typing Helper ---

    @Test
    fun `shouldSyncTimePickerFromExternal ignores own echoed value and syncs external changes`() {
        assertFalse(MediaUtils.shouldSyncTimePickerFromExternal(timeValue = "00:00:02", lastEmitted = "00:00:02"))
        assertTrue(MediaUtils.shouldSyncTimePickerFromExternal(timeValue = "00:01:30", lastEmitted = "00:00:02"))
        assertTrue(MediaUtils.shouldSyncTimePickerFromExternal(timeValue = "00:00:00", lastEmitted = null))
    }

    // --- M7: History Status Parsing ---

    @Test
    fun `parseHistoryStatus distinguishes success cancelled and failed details`() {
        val ok = MediaUtils.parseHistoryStatus("Success")
        assertTrue(ok.isSuccess)
        assertNull(ok.errorDetail)

        val cancelled = MediaUtils.parseHistoryStatus("Cancelled")
        assertTrue(cancelled.isCancelled)
        assertNull(cancelled.errorDetail)

        val failed = MediaUtils.parseHistoryStatus("Failed: HTTP Error 403: Forbidden")
        assertFalse(failed.isSuccess)
        assertFalse(failed.isCancelled)
        assertEquals("HTTP Error 403: Forbidden", failed.errorDetail)
    }
}
