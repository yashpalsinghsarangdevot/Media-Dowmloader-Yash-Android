package com.mdownloader.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.arthenica.ffmpegkit.FFmpegKit
import com.mdownloader.MediaDownloaderApp
import com.mdownloader.data.DownloadHistory
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val channelId = "download_channel"
    private val notificationId = 101

    private val ansiRegex = Regex("""\u001B\[[;\d]*m""")
    private val speedRegex = Regex("""at\s+([\d.]+\s*[KMG]?i?B/s)""", RegexOption.IGNORE_CASE)
    private val etaRegex = Regex("""ETA\s+(\d+:\d+(?::\d+)?)""", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("""of\s+~?([\d.]+\s*[KMG]?i?B)""", RegexOption.IGNORE_CASE)
    private val ffmpegTimeRegex = Regex("""time=(\d+):(\d+):(\d+)""")
    private val ffmpegSizeRegex = Regex("""size=\s*([\d.]+\s*[KMG]?i?B)""", RegexOption.IGNORE_CASE)
    private val ffmpegSpeedRegex = Regex("""speed=\s*([\d.]+x)""", RegexOption.IGNORE_CASE)

    override suspend fun doWork(): Result {
        val url = inputData.getString("url") ?: return Result.failure()
        val title = inputData.getString("title") ?: "video"
        val formatId = inputData.getString("formatId") ?: "best"
        val category = inputData.getString("category") ?: "Video"
        val enableTrimming = inputData.getBoolean("enableTrimming", false)
        val startTime = inputData.getString("startTime") ?: "00:00:00"
        val endTime = inputData.getString("endTime") ?: "00:00:00"
        val playlistMode = inputData.getBoolean("playlistMode", false)
        val downloadThumbnail = inputData.getBoolean("downloadThumbnail", false)
        val speedLimitKB = inputData.getInt("speedLimitKB", 0)

        try {
            setForeground(createForegroundInfo(0, title))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val appDir = File(downloadsDir, "MediaDownloader")
        if (!appDir.exists()) appDir.mkdirs()

        val cleanTitle = title.replace("[^a-zA-Z0-9._ -]".toRegex(), "_").take(80).trim()
        val timestamp = System.currentTimeMillis()
        val extension = if (category.contains("Audio")) "mp3" else "mp4"

        val tempFilePrefix = "temp_$timestamp"
        val finalFile = File(appDir, "${cleanTitle}_$timestamp.$extension")

        // Keep CPU awake so downloads never pause/drop if the user turns off the screen
        val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MDownloader::DownloadWakeLock")
        try {
            wakeLock?.acquire(60 * 60 * 1000L) // up to 1 hour safety cap
        } catch (_: Exception) {}

        return try {
            val request = YoutubeDLRequest(url)
            request.addOption("--no-mtime")
            val ytDlpTempFile = File(applicationContext.cacheDir, "$tempFilePrefix.%(ext)s")
            request.addOption("-o", ytDlpTempFile.absolutePath)

            if (speedLimitKB > 0) {
                request.addOption("-r", "${speedLimitKB}K")
            }
            if (playlistMode) {
                request.addOption("--yes-playlist")
            } else {
                request.addOption("--no-playlist")
            }

            // Native section download: downloads ONLY the trimmed time range (saves data & time)
            if (enableTrimming && isValidRange(startTime, endTime)) {
                request.addOption("--download-sections", "*$startTime-$endTime")
                request.addOption("--force-keyframes-at-cuts")
            }

            if (category.contains("Audio")) {
                request.addOption("-f", if (formatId != "best") formatId else "bestaudio/best")
            } else if (category.contains("Video-Only")) {
                request.addOption("-f", if (formatId != "best") formatId else "bestvideo/best")
            } else {
                if (formatId != "best") {
                    request.addOption("-f", "$formatId+bestaudio/best")
                } else {
                    request.addOption("-f", "bestvideo+bestaudio/best")
                }
                request.addOption("--merge-output-format", "mp4")
            }

            val trimDurationSec = if (enableTrimming && isValidRange(startTime, endTime)) {
                (parseSeconds(endTime) - parseSeconds(startTime)).coerceAtLeast(1)
            } else 0

            YoutubeDL.getInstance().execute(request) { progress, etaInSeconds, rawLine ->
                val line = ansiRegex.replace(rawLine, "")
                val ffTime = ffmpegTimeRegex.find(line)

                val computedProgress: Float
                val cleanSpeed: String
                val cleanEta: String
                val stage: String

                if (ffTime != null && trimDurationSec > 0) {
                    val curSec = (ffTime.groupValues[1].toIntOrNull() ?: 0) * 3600 +
                        (ffTime.groupValues[2].toIntOrNull() ?: 0) * 60 +
                        (ffTime.groupValues[3].toIntOrNull() ?: 0)
                    computedProgress = ((curSec.toFloat() / trimDurationSec.toFloat()) * 100f).coerceIn(0f, 99f)
                    val ffSize = ffmpegSizeRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val ffSpd = ffmpegSpeedRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    cleanSpeed = listOf(ffSize, ffSpd).filter { it.isNotBlank() }.joinToString(" • ")
                    val remSec = (trimDurationSec - curSec).coerceAtLeast(0).toLong()
                    cleanEta = formatEta(remSec)
                    stage = "Fast Trimming..."
                } else {
                    computedProgress = if (progress < 0f) -1f else progress.coerceIn(0f, 100f)
                    val spd = speedRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val sz = sizeRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    cleanSpeed = listOf(sz, spd).filter { it.isNotBlank() }.joinToString(" • ")
                    cleanEta = if (etaInSeconds > 0L) {
                        formatEta(etaInSeconds)
                    } else {
                        etaRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    }
                    stage = when {
                        line.contains("[Merger]", ignoreCase = true) -> "Merging Video & Audio..."
                        line.contains("ffmpeg", ignoreCase = true) -> "Processing..."
                        computedProgress >= 99.5f -> "Finalizing..."
                        computedProgress < 0f -> "Connecting..."
                        else -> "Downloading..."
                    }
                }

                val progressData = workDataOf(
                    "progress" to computedProgress,
                    "eta" to cleanEta,
                    "speed" to cleanSpeed,
                    "stage" to stage
                )
                setProgressAsync(progressData)
                val notifProg = if (computedProgress < 0f) 0 else computedProgress.toInt()
                notificationManager.notify(notificationId, createNotification(notifProg, title))
            }

            // Find the actual downloaded file in cacheDir
            val downloadedFile = applicationContext.cacheDir.listFiles()
                ?.filter { it.name.startsWith(tempFilePrefix) && !it.name.endsWith(".part") }
                ?.maxByOrNull { it.length() }
                ?: throw IllegalStateException("Downloaded file not found")

            if (category.contains("Audio")) {
                setProgressAsync(workDataOf("progress" to 98f, "eta" to "", "speed" to "", "stage" to "Converting to MP3..."))
                FFmpegKit.execute("-i \"${downloadedFile.absolutePath}\" -vn -acodec libmp3lame -ab 320k \"${finalFile.absolutePath}\" -y")
                if (finalFile.exists() && finalFile.length() > 0) {
                    downloadedFile.delete()
                } else {
                    robustMove(downloadedFile, finalFile)
                }
            } else {
                robustMove(downloadedFile, finalFile)
            }

            if (downloadThumbnail) {
                try {
                    val thumbRequest = YoutubeDLRequest(url)
                    if (!playlistMode) thumbRequest.addOption("--no-playlist")
                    thumbRequest.addOption("--skip-download")
                    thumbRequest.addOption("--write-thumbnail")
                    val thumbPrefix = "${cleanTitle}_${timestamp}_thumb"
                    thumbRequest.addOption("-o", File(appDir, "$thumbPrefix.%(ext)s").absolutePath)
                    YoutubeDL.getInstance().execute(thumbRequest)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            MediaScannerConnection.scanFile(applicationContext, arrayOf(finalFile.absolutePath), null) { _, _ -> }

            val history = DownloadHistory(
                title = title,
                category = category,
                status = "Success",
                savePath = finalFile.absolutePath,
                url = url
            )
            (applicationContext as MediaDownloaderApp).repository.insert(history)

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            val history = DownloadHistory(
                title = title,
                category = category,
                status = "Failed: ${e.message?.take(80) ?: "Unknown error"}",
                savePath = "",
                url = url
            )
            (applicationContext as MediaDownloaderApp).repository.insert(history)
            Result.failure()
        } finally {
            try {
                if (wakeLock?.isHeld == true) wakeLock.release()
            } catch (_: Exception) {}
        }
    }

    private fun isValidRange(start: String, end: String): Boolean {
        return try {
            val s = parseSeconds(start)
            val e = parseSeconds(end)
            e > s
        } catch (_: Exception) {
            false
        }
    }

    private fun parseSeconds(time: String): Int {
        val parts = time.trim().split(":").map { it.toInt() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0
        }
    }

    private fun formatEta(seconds: Long): String {
        if (seconds <= 0L) return "--:--"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    private fun robustMove(source: File, dest: File) {
        if (!source.renameTo(dest)) {
            FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    val sourceChannel = input.channel
                    val destChannel = output.channel
                    sourceChannel.transferTo(0, sourceChannel.size(), destChannel)
                }
            }
            source.delete()
        }
    }

    private fun createForegroundInfo(progress: Int, title: String): ForegroundInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Downloads", NotificationManager.IMPORTANCE_LOW)
            notificationManager.createNotificationChannel(channel)
        }
        val notification = createNotification(progress, title)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun createNotification(progress: Int, title: String) = NotificationCompat.Builder(applicationContext, channelId)
        .setContentTitle("Downloading $title")
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setProgress(100, progress, false)
        .setOngoing(true)
        .build()
}
