package com.mdownloader.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mdownloader.MediaDownloaderApp
import com.mdownloader.data.DownloadHistory
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import com.arthenica.ffmpegkit.FFmpegKit

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val channelId = "download_channel"
    private val notificationId = 101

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

        setForeground(createForegroundInfo(0, title))

        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val appDir = File(downloadsDir, "MediaDownloader")
        if (!appDir.exists()) appDir.mkdirs()

        val cleanTitle = title.replace("[^a-zA-Z0-9.-]".toRegex(), "_")
        val timestamp = System.currentTimeMillis()
        val extension = if (category.contains("Audio")) "mp3" else "mp4"

        val tempFilePrefix = "temp_$timestamp"
        val finalFile = File(appDir, "${cleanTitle}_$timestamp.$extension")

        return try {
            val request = YoutubeDLRequest(url)
            request.addOption("--no-mtime")
            // Use a specific path in cache for yt-dlp
            val ytDlpTempFile = File(applicationContext.cacheDir, "$tempFilePrefix.ext")
            request.addOption("-o", ytDlpTempFile.absolutePath)
            if (speedLimitKB > 0) {
                request.addOption("-r", "${speedLimitKB}k")
            }
            if (playlistMode) {
                request.addOption("--yes-playlist")
            } else {
                request.addOption("--no-playlist")
            }

            if (category.contains("Audio")) {
                request.addOption("-f", if (formatId != "best") formatId else "bestaudio")
            } else if (category.contains("Video-Only")) {
                request.addOption("-f", if (formatId != "best") formatId else "bestvideo")
            } else {
                if (formatId != "best") {
                    request.addOption("-f", "$formatId+bestaudio/best")
                } else {
                    request.addOption("-f", "bestvideo+bestaudio/best")
                }
            }

            YoutubeDL.getInstance().execute(request) { progress, eta, speed ->
                val progressData = workDataOf(
                    "progress" to progress,
                    "eta" to eta,
                    "speed" to speed
                )
                setProgressAsync(progressData)
                notificationManager.notify(notificationId, createNotification(progress.toInt(), title))
            }

            // Find the actual file downloaded
            val downloadedFile = applicationContext.cacheDir.listFiles()?.find { it.name.startsWith(tempFilePrefix) }
                ?: ytDlpTempFile

            if (enableTrimming) {
                val duration = calculateDuration(startTime, endTime)
                val cmd = if (category.contains("Audio")) {
                    "-i \"${downloadedFile.absolutePath}\" -ss $startTime -t $duration -acodec libmp3lame -ab 320k \"${finalFile.absolutePath}\" -y"
                } else {
                    // Trim for both Video and Video-Only
                    "-i \"${downloadedFile.absolutePath}\" -ss $startTime -t $duration -c copy \"${finalFile.absolutePath}\" -y"
                }
                FFmpegKit.execute(cmd)
                if (finalFile.exists() && finalFile.length() > 0) {
                    downloadedFile.delete()
                } else {
                    robustMove(downloadedFile, finalFile)
                }
            } else {
                if (category.contains("Audio")) {
                    FFmpegKit.execute("-i \"${downloadedFile.absolutePath}\" -acodec libmp3lame -ab 320k \"${finalFile.absolutePath}\" -y")
                    downloadedFile.delete()
                } else {
                    robustMove(downloadedFile, finalFile)
                }
            }

            if (downloadThumbnail) {
                try {
                    val thumbRequest = YoutubeDLRequest(url)
                    if (!playlistMode) thumbRequest.addOption("--no-playlist")
                    thumbRequest.addOption("--write-thumbnail")
                    thumbRequest.addOption("-o", "${finalFile.absolutePath}.%(ext)s")
                    YoutubeDL.getInstance().execute(thumbRequest)
                    // Move thumbnail to proper name
                    val baseName = finalFile.absolutePath
                    val thumbCandidates = applicationContext.cacheDir.listFiles()?.filter { it.name.startsWith(baseName) } ?: emptyArray()
                    val thumbExt = thumbCandidates.firstOrNull { it.extension.lowercase() in setOf("jpg", "jpeg", "webp", "png") }
                    if (thumbExt != null) {
                        val destThumb = File(appDir, "${cleanTitle}_$timestamp.thumb.${thumbExt.extension.lowercase()}")
                        thumbExt.copyTo(destThumb, overwrite = true)
                    }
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
            val history = DownloadHistory(title = title, category = category, status = "Failed: ${e.message}", savePath = "", url = url)
            (applicationContext as MediaDownloaderApp).repository.insert(history)
            Result.failure()
        }
    }

    private fun robustMove(source: File, dest: File) {
        if (!source.renameTo(dest)) {
            // Manual copy if rename fails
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

    private fun calculateDuration(start: String, end: String): String {
        try {
            val startParts = start.split(":").map { it.toInt() }
            val endParts = end.split(":").map { it.toInt() }
            val startSeconds = startParts[0] * 3600 + startParts[1] * 60 + startParts[2]
            val endSeconds = endParts[0] * 3600 + endParts[1] * 60 + endParts[2]
            val durationSeconds = endSeconds - startSeconds
            if (durationSeconds <= 0) return "00:00:30"
            val h = durationSeconds / 3600
            val m = (durationSeconds % 3600) / 60
            val s = durationSeconds % 60
            return String.format("%02d:%02d:%02d", h, m, s)
        } catch (e: Exception) {
            return "00:01:00"
        }
    }

    private fun createForegroundInfo(progress: Int, title: String): ForegroundInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Downloads", NotificationManager.IMPORTANCE_LOW)
            notificationManager.createNotificationChannel(channel)
        }
        return ForegroundInfo(notificationId, createNotification(progress, title))
    }

    private fun createNotification(progress: Int, title: String) = NotificationCompat.Builder(applicationContext, channelId)
        .setContentTitle("Downloading $title")
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setProgress(100, progress, false)
        .setOngoing(true)
        .build()
}