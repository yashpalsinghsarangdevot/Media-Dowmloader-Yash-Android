package com.mdownloader.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mdownloader.MediaDownloaderApp
import com.mdownloader.data.AppDatabase
import com.mdownloader.data.DownloadHistory
import com.mdownloader.util.MediaStorageHelper
import com.mdownloader.util.MediaUtils
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val channelId = "download_channel"
    private val notificationId = id.hashCode().let { if (it == 0) 101 else it }
    private val completionNotificationId = (notificationId xor 0x5A5A5A5A).let {
        if (it == 0 || it == notificationId) notificationId + 1 else it
    }

    private val ansiRegex = Regex("""\u001B\[[;\d]*m""")
    private val speedRegex = Regex("""at\s+([\d.]+\s*[KMG]?i?B/s)""", RegexOption.IGNORE_CASE)
    private val etaRegex = Regex("""ETA\s+(\d+:\d+(?::\d+)?)""", RegexOption.IGNORE_CASE)
    private val sizeRegex = Regex("""of\s+~?([\d.]+\s*[KMG]?i?B)""", RegexOption.IGNORE_CASE)
    private val ffmpegTimeRegex = Regex("""time=(\d+):(\d+):(\d+)""")
    private val ffmpegSizeRegex = Regex("""size=\s*([\d.]+\s*[KMG]?i?B)""", RegexOption.IGNORE_CASE)
    private val ffmpegSpeedRegex = Regex("""speed=\s*([\d.]+x)""", RegexOption.IGNORE_CASE)

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val title = inputData.getString("title") ?: "media"
        return createForegroundInfo(progress = -1, title = title, stage = "Preparing download...")
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val url = inputData.getString("url")
            ?: return@withContext Result.failure(workDataOf("error" to "Missing download URL"))
        val title = inputData.getString("title")?.takeIf { it.isNotBlank() } ?: "media"
        val formatSelector = inputData.getString("formatSelector")
            ?: inputData.getString("formatId")
            ?: "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best"
        val selectedHeight = inputData.getInt("selectedHeight", 0)
        val audioBitrate = inputData.getInt("audioBitrate", 320).coerceIn(64, 320)
        val category = inputData.getString("category") ?: "Video (Full)"
        val enableTrimming = inputData.getBoolean("enableTrimming", false)
        val startTime = inputData.getString("startTime") ?: "00:00:00"
        val endTime = inputData.getString("endTime") ?: "00:00:00"
        val playlistMode = inputData.getBoolean("playlistMode", false)
        val downloadThumbnail = inputData.getBoolean("downloadThumbnail", false)
        val speedLimitKB = inputData.getInt("speedLimitKB", 0)

        val isAudioOnly = category.contains("Audio", ignoreCase = true)
        val isVideoOnly = category.contains("Video-Only", ignoreCase = true)

        if (enableTrimming && !MediaUtils.isValidTrimRange(startTime, endTime)) {
            val msg = "Invalid trim range: end time ($endTime) must be after start time ($startTime)"
            recordHistory(title, category, "Failed: $msg", "", url)
            return@withContext Result.failure(workDataOf("error" to msg))
        }

        try {
            setForeground(createForegroundInfo(progress = -1, title = title, stage = "Connecting..."))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val cleanTitle = MediaUtils.sanitizeFilename(title)
        val timestamp = System.currentTimeMillis()
        val tempFilePrefix = "temp_$timestamp"
        val playlistDir = if (playlistMode) File(applicationContext.cacheDir, "playlist_$timestamp") else null
        val processId = id.toString()

        val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MDownloader::DownloadWakeLock")
        try {
            wakeLock?.acquire(60 * 60 * 1000L)
        } catch (_: Exception) {
        }

        try {
            MediaDownloaderApp.ensureEngineReady(applicationContext)

            val request = YoutubeDLRequest(url)
            request.addOption("--no-mtime")

            if (playlistMode && playlistDir != null) {
                playlistDir.mkdirs()
                request.addOption("--yes-playlist")
                request.addOption(
                    "-o",
                    File(playlistDir, "%(playlist_index)03d - %(title).80s.%(ext)s").absolutePath
                )
            } else {
                request.addOption("--no-playlist")
                val ytDlpTempFile = File(applicationContext.cacheDir, "$tempFilePrefix.%(ext)s")
                request.addOption("-o", ytDlpTempFile.absolutePath)
            }

            if (speedLimitKB > 0) {
                request.addOption("-r", "${speedLimitKB}K")
            }

            // M5: Write & convert thumbnail during primary yt-dlp request (no duplicate network fetch)
            if (downloadThumbnail) {
                request.addOption("--write-thumbnail")
                request.addOption("--convert-thumbnails", "jpg")
            }

            // M3: Native section download; omit --force-keyframes-at-cuts for audio-only
            val validTrim = enableTrimming && MediaUtils.isValidTrimRange(startTime, endTime)
            if (validTrim) {
                request.addOption("--download-sections", "*$startTime-$endTime")
                if (!isAudioOnly) {
                    request.addOption("--force-keyframes-at-cuts")
                }
            }

            val effectiveSelector = if (playlistMode) {
                MediaUtils.buildPlaylistFormatSelector(category, selectedHeight)
            } else {
                formatSelector
            }

            when {
                isAudioOnly -> {
                    request.addOption("-f", effectiveSelector.ifBlank { "bestaudio/best" })
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                    request.addOption("--audio-quality", "${audioBitrate}K")
                }
                isVideoOnly -> {
                    request.addOption("-f", effectiveSelector.ifBlank { "bestvideo/best" })
                    request.addOption("--remux-video", "mp4")
                    request.addOption("--postprocessor-args", "VideoRemuxer:-an")
                }
                else -> {
                    request.addOption(
                        "-f",
                        effectiveSelector.ifBlank { "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best" }
                    )
                    request.addOption("--merge-output-format", "mp4")
                }
            }

            val trimDurationSec = if (validTrim) {
                (MediaUtils.parseTimeToSeconds(endTime) - MediaUtils.parseTimeToSeconds(startTime))
                    .coerceAtLeast(1)
            } else {
                0
            }

            // H7: Progress throttling (400ms / stage change) + preserve last valid values
            var lastProgress = -1f
            var lastSpeed = ""
            var lastEta = ""
            var lastStage = "Connecting..."
            var lastDispatchMs = 0L

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, rawLine ->
                val line = ansiRegex.replace(rawLine, "")
                val ffTime = ffmpegTimeRegex.find(line)

                val computedProgress: Float
                val stage: String

                if (ffTime != null && trimDurationSec > 0) {
                    val curSec = (ffTime.groupValues[1].toIntOrNull() ?: 0) * 3600 +
                        (ffTime.groupValues[2].toIntOrNull() ?: 0) * 60 +
                        (ffTime.groupValues[3].toIntOrNull() ?: 0)
                    computedProgress = ((curSec.toFloat() / trimDurationSec.toFloat()) * 100f)
                        .coerceIn(0f, 99f)
                    val ffSize = ffmpegSizeRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val ffSpd = ffmpegSpeedRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val combined = listOf(ffSize, ffSpd).filter { it.isNotBlank() }.joinToString(" • ")
                    if (combined.isNotBlank()) lastSpeed = combined
                    val remSec = (trimDurationSec - curSec).coerceAtLeast(0).toLong()
                    lastEta = MediaUtils.formatEta(remSec)
                    stage = "Fast Trimming..."
                    lastProgress = computedProgress
                } else {
                    if (progress >= 0f) {
                        lastProgress = progress.coerceIn(0f, 100f)
                    }
                    computedProgress = lastProgress

                    val spd = speedRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val sz = sizeRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    val combined = listOf(sz, spd).filter { it.isNotBlank() }.joinToString(" • ")
                    if (combined.isNotBlank()) lastSpeed = combined

                    val parsedEta = if (etaInSeconds > 0L) {
                        MediaUtils.formatEta(etaInSeconds)
                    } else {
                        etaRegex.find(line)?.groupValues?.getOrNull(1) ?: ""
                    }
                    if (parsedEta.isNotBlank()) lastEta = parsedEta

                    stage = when {
                        line.contains("[ExtractAudio]", ignoreCase = true) -> "Converting to MP3..."
                        line.contains("[Merger]", ignoreCase = true) -> "Merging Video & Audio..."
                        line.contains("[VideoRemuxer]", ignoreCase = true) -> "Remuxing Video..."
                        line.contains("ffmpeg", ignoreCase = true) -> "Processing..."
                        computedProgress >= 99.5f -> "Finalizing..."
                        computedProgress < 0f -> "Connecting..."
                        else -> "Downloading..."
                    }
                }

                val now = System.currentTimeMillis()
                val stageChanged = stage != lastStage
                if (stageChanged || (now - lastDispatchMs) >= 400L) {
                    lastStage = stage
                    lastDispatchMs = now
                    setProgressAsync(
                        workDataOf(
                            "progress" to computedProgress,
                            "eta" to lastEta,
                            "speed" to lastSpeed,
                            "stage" to stage
                        )
                    )
                    val notifProg = if (computedProgress < 0f) -1 else computedProgress.toInt()
                    notificationManager.notify(notificationId, createProgressNotification(notifProg, title, stage))
                }
            }

            setProgressAsync(
                workDataOf(
                    "progress" to 99f,
                    "eta" to "",
                    "speed" to lastSpeed,
                    "stage" to "Saving to Downloads..."
                )
            )

            val savedLocation: String
            if (playlistMode && playlistDir != null) {
                val allFiles = playlistDir.listFiles()
                    ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                    ?.sortedBy { it.name }
                    .orEmpty()

                val mediaFiles = allFiles.filterNot { isThumbnailFile(it) }
                if (mediaFiles.isEmpty()) {
                    throw IllegalStateException("No playlist media files were downloaded")
                }

                for (file in allFiles) {
                    if (!downloadThumbnail && isThumbnailFile(file)) continue
                    val ext = file.extension.ifBlank { if (isAudioOnly) "mp3" else "mp4" }
                    val base = MediaUtils.sanitizeFilename(file.nameWithoutExtension)
                    MediaStorageHelper.saveToDownloads(
                        context = applicationContext,
                        sourceFile = file,
                        displayName = "$base.$ext",
                        mimeType = MediaStorageHelper.mimeTypeForExtension(ext),
                        subDir = cleanTitle
                    )
                }
                savedLocation = "Downloads/MediaDownloader/$cleanTitle (${mediaFiles.size} files)"
            } else {
                val candidates = applicationContext.cacheDir.listFiles()
                    ?.filter {
                        it.isFile &&
                            it.name.startsWith(tempFilePrefix) &&
                            !it.name.endsWith(".part") &&
                            !it.name.endsWith(".ytdl")
                    }
                    .orEmpty()

                val thumbFiles = candidates.filter { isThumbnailFile(it) }
                val mediaFile = candidates
                    .filterNot { isThumbnailFile(it) }
                    .maxByOrNull { it.length() }
                    ?: throw IllegalStateException("Downloaded file not found")

                val actualExt = mediaFile.extension.ifBlank { if (isAudioOnly) "mp3" else "mp4" }
                val displayName = "${cleanTitle}_$timestamp.$actualExt"
                savedLocation = MediaStorageHelper.saveToDownloads(
                    context = applicationContext,
                    sourceFile = mediaFile,
                    displayName = displayName,
                    mimeType = MediaStorageHelper.mimeTypeForExtension(actualExt)
                )

                if (downloadThumbnail) {
                    thumbFiles.forEach { thumb ->
                        runCatching {
                            val thumbExt = thumb.extension.ifBlank { "jpg" }
                            MediaStorageHelper.saveToDownloads(
                                context = applicationContext,
                                sourceFile = thumb,
                                displayName = "${cleanTitle}_${timestamp}_thumb.$thumbExt",
                                mimeType = MediaStorageHelper.mimeTypeForExtension(thumbExt)
                            )
                        }
                    }
                }
            }

            recordHistory(title, category, "Success", savedLocation, url)
            postCompletionNotification(title = title, success = true, detail = "Saved to $savedLocation")
            Result.success(workDataOf("savePath" to savedLocation))
        } catch (e: CancellationException) {
            runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
            withContext(NonCancellable) {
                recordHistory(title, category, "Cancelled", "", url)
                notificationManager.cancel(notificationId)
            }
            throw e
        } catch (e: YoutubeDL.CanceledException) {
            withContext(NonCancellable) {
                recordHistory(title, category, "Cancelled", "", url)
                notificationManager.cancel(notificationId)
            }
            Result.failure(workDataOf("error" to "Download cancelled"))
        } catch (e: Exception) {
            e.printStackTrace()
            val errorMsg = e.message?.take(160)?.ifBlank { "Unknown download error" } ?: "Unknown download error"
            recordHistory(title, category, "Failed: $errorMsg", "", url)
            postCompletionNotification(title = title, success = false, detail = errorMsg)
            Result.failure(workDataOf("error" to errorMsg))
        } finally {
            // C4 & C7: Always clean up temp files and temp playlist directories
            runCatching {
                applicationContext.cacheDir.listFiles()
                    ?.filter { it.name.startsWith(tempFilePrefix) }
                    ?.forEach { it.deleteRecursively() }
            }
            runCatching {
                playlistDir?.deleteRecursively()
            }
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
        }
    }

    private fun isThumbnailFile(file: File): Boolean {
        return file.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")
    }

    private suspend fun recordHistory(
        title: String,
        category: String,
        status: String,
        savePath: String,
        url: String
    ) {
        runCatching {
            val dao = AppDatabase.getDatabase(applicationContext).downloadDao()
            dao.insertDownload(
                DownloadHistory(
                    title = title,
                    category = category,
                    status = status,
                    savePath = savePath,
                    url = url
                )
            )
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(progress: Int, title: String, stage: String): ForegroundInfo {
        ensureNotificationChannel()
        val notification = createProgressNotification(progress, title, stage)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun createProgressNotification(progress: Int, title: String, stage: String): Notification {
        val indeterminate = progress < 0
        return NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle(title)
            .setContentText(stage)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, if (indeterminate) 0 else progress.coerceIn(0, 100), indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun postCompletionNotification(title: String, success: Boolean, detail: String) {
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle(if (success) "Download complete" else "Download failed")
            .setContentText("$title — $detail")
            .setSmallIcon(
                if (success) android.R.drawable.stat_sys_download_done
                else android.R.drawable.stat_notify_error
            )
            .setOngoing(false)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(completionNotificationId, notification)
    }
}
