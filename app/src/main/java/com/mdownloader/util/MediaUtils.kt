package com.mdownloader.util

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

data class VideoFormatInfo(
    val formatId: String,
    val height: Int,
    val fps: Int,
    val abr: Int,
    val vcodec: String,
    val acodec: String,
    val ext: String,
    val note: String
)

data class QualityOption(
    val label: String,
    val formatSelector: String,
    val height: Int = 0,
    val fps: Int = 0,
    val abr: Int = 0
)

data class ParsedHistoryStatus(
    val isSuccess: Boolean,
    val isCancelled: Boolean,
    val errorDetail: String?
)

object MediaUtils {

    private val ILLEGAL_FILENAME_CHARS = Regex("""[\\/:*?"<>|\p{Cntrl}]""")
    private val MULTISPACE_REGEX = Regex("""\s+""")
    private val URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

    /**
     * M4: Preserves Unicode/non-Latin characters while stripping illegal filesystem & control chars,
     * collapsing whitespace, trimming leading/trailing dots & spaces, capping at 80 chars,
     * and falling back to "media".
     */
    fun sanitizeFilename(raw: String): String {
        val cleaned = raw
            .replace(ILLEGAL_FILENAME_CHARS, "")
            .replace(MULTISPACE_REGEX, " ")
            .trim { it == '.' || it.isWhitespace() }
            .take(80)
            .trim { it == '.' || it.isWhitespace() }
        return cleaned.ifEmpty { "media" }
    }

    /**
     * H4: Extracts the first http/https URL from shared caption text.
     */
    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = URL_REGEX.find(text) ?: return null
        val cleaned = match.value.trimEnd('.', ',', ';', '!', '?', ')', ']', '}', '"', '\'')
        return cleaned.ifBlank { null }
    }

    fun splitTimeParts(time: String): Triple<String, String, String> {
        val nums = time.trim().split(":").map { part -> part.filter { it.isDigit() } }
        return when (nums.size) {
            3 -> Triple(
                nums[0].padStart(2, '0').takeLast(2),
                nums[1].padStart(2, '0').takeLast(2),
                nums[2].padStart(2, '0').takeLast(2)
            )
            2 -> Triple(
                "00",
                nums[0].padStart(2, '0').takeLast(2),
                nums[1].padStart(2, '0').takeLast(2)
            )
            1 -> Triple(
                "00",
                "00",
                nums[0].padStart(2, '0').takeLast(2)
            )
            else -> Triple("00", "00", "00")
        }
    }

    private fun parseTimeStrict(time: String): Int? {
        val trimmed = time.trim()
        if (trimmed.isEmpty()) return null
        val rawParts = trimmed.split(":")
        if (rawParts.size !in 1..3) return null
        val parts = rawParts.map { it.toIntOrNull() ?: return null }
        if (parts.any { it < 0 }) return null
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> null
        }
    }

    fun parseTimeToSeconds(time: String): Int {
        return parseTimeStrict(time)?.coerceAtLeast(0) ?: 0
    }

    fun isValidTrimRange(start: String, end: String): Boolean {
        val s = parseTimeStrict(start) ?: return false
        val e = parseTimeStrict(end) ?: return false
        return s >= 0 && e > s
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        if (safe == 0) return "00:00"
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun formatSecondsToHHMMSS(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatEta(seconds: Long): String {
        if (seconds <= 0L) return "--:--"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    /**
     * C5: Structured quality options with numeric (height desc, fps desc) sorting so 2160p (4K)
     * always sorts above 1080p60/720p60, supporting VP9/AV1 4K streams and proper -f selectors.
     */
    fun buildQualityOptions(formats: List<VideoFormatInfo>, category: String): List<QualityOption> {
        if (category.contains("Audio", ignoreCase = true)) {
            return listOf(
                QualityOption(label = "320 kbps (Best)", formatSelector = "bestaudio/best", abr = 320),
                QualityOption(label = "192 kbps (High)", formatSelector = "bestaudio/best", abr = 192),
                QualityOption(label = "128 kbps (Standard)", formatSelector = "bestaudio/best", abr = 128)
            )
        }

        val isVideoOnly = category.contains("Video-Only", ignoreCase = true)

        val candidates = formats.filter { f ->
            val hasVideo = f.vcodec.isNotBlank() && !f.vcodec.equals("none", ignoreCase = true)
            val isNoAudio = f.acodec.equals("none", ignoreCase = true)
            f.formatId.isNotBlank() && hasVideo && f.height > 0 && (!isVideoOnly || isNoAudio)
        }

        val sorted = candidates.sortedWith(
            compareByDescending<VideoFormatInfo> { it.height }
                .thenByDescending { it.fps }
                .thenByDescending { if (it.ext.equals("mp4", ignoreCase = true)) 1 else 0 }
        )

        val seenBuckets = LinkedHashSet<Pair<Int, Int>>()
        val options = mutableListOf<QualityOption>()

        for (f in sorted) {
            val fpsBucket = if (f.fps >= 48) f.fps else 0
            val key = f.height to fpsBucket
            if (seenBuckets.add(key)) {
                val fpsSuffix = if (f.fps >= 48) "${f.fps}" else ""
                val badge = when {
                    f.height >= 2160 -> " (4K)"
                    f.height >= 1440 -> " (2K)"
                    else -> ""
                }
                val label = "${f.height}p$fpsSuffix$badge"
                val selector = if (isVideoOnly) {
                    "${f.formatId}/bestvideo[height<=${f.height}]/bestvideo"
                } else {
                    val fid = f.formatId
                    "$fid+bestaudio[ext=m4a]/$fid+bestaudio/$fid/bestvideo[ext=mp4]+bestaudio[ext=m4a]/best"
                }
                options.add(
                    QualityOption(
                        label = label,
                        formatSelector = selector,
                        height = f.height,
                        fps = f.fps
                    )
                )
            }
        }

        if (options.isNotEmpty()) return options

        return if (isVideoOnly) {
            listOf(QualityOption(label = "Best Video-Only", formatSelector = "bestvideo/best"))
        } else {
            listOf(
                QualityOption(
                    label = "Best Quality",
                    formatSelector = "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
                )
            )
        }
    }

    /**
     * C7: Generic height/category format selector for playlist items (never binds a single-video formatId).
     */
    fun buildPlaylistFormatSelector(category: String, maxHeight: Int): String {
        return when {
            category.contains("Audio", ignoreCase = true) -> "bestaudio/best"
            category.contains("Video-Only", ignoreCase = true) -> {
                if (maxHeight > 0) "bestvideo[height<=$maxHeight]/bestvideo" else "bestvideo/best"
            }
            else -> {
                if (maxHeight > 0) {
                    "bestvideo[height<=$maxHeight]+bestaudio[ext=m4a]/bestvideo[height<=$maxHeight]+bestaudio/best[height<=$maxHeight]/best"
                } else {
                    "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
                }
            }
        }
    }

    /**
     * C2: Copies stream in 64KB buffered chunks and verifies exact byte count.
     */
    fun copyStreamVerified(
        input: InputStream,
        output: OutputStream,
        expectedBytes: Long,
        bufferSize: Int = 64 * 1024
    ): Long {
        val copied = input.copyTo(output, bufferSize)
        output.flush()
        if (expectedBytes >= 0L && copied != expectedBytes) {
            throw IOException("Incomplete copy: expected $expectedBytes bytes, copied $copied bytes")
        }
        return copied
    }

    /**
     * C2: Copies a file safely using a buffered stream loop (never FileChannel.transferTo)
     * and verifies byte count before returning.
     */
    fun copyFileBuffered(source: File, dest: File): Long {
        if (!source.exists() || !source.isFile) {
            throw IOException("Source file does not exist: ${source.absolutePath}")
        }
        val expected = source.length()
        dest.parentFile?.mkdirs()
        try {
            val copied = FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    copyStreamVerified(input, output, expected)
                }
            }
            if (dest.length() != expected) {
                throw IOException("Destination size mismatch: expected $expected, actual ${dest.length()}")
            }
            return copied
        } catch (e: Exception) {
            if (dest.exists()) dest.delete()
            throw e
        }
    }

    /**
     * C3: Avoid overwriting user's in-progress typing when ViewModel echoes back the same formatted value.
     */
    fun shouldSyncTimePickerFromExternal(timeValue: String, lastEmitted: String?): Boolean {
        return timeValue != lastEmitted
    }

    /**
     * M7: Classifies DownloadHistory status and extracts error details for display.
     */
    fun parseHistoryStatus(status: String): ParsedHistoryStatus {
        val isSuccess = status.equals("Success", ignoreCase = true) ||
            status.equals("Finished", ignoreCase = true)
        val isCancelled = status.equals("Cancelled", ignoreCase = true)
        val errorDetail = if (!isSuccess && !isCancelled) {
            status.removePrefix("Failed:").trim().ifBlank { null }
        } else {
            null
        }
        return ParsedHistoryStatus(
            isSuccess = isSuccess,
            isCancelled = isCancelled,
            errorDetail = errorDetail
        )
    }
}
