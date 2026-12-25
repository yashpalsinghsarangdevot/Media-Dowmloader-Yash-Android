package com.mdownloader.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mdownloader.data.DownloadHistory
import com.mdownloader.data.DownloadRepository
import com.mdownloader.worker.DownloadWorker
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class FormatDetail(
    val id: String,
    val note: String,
    val ext: String,
    val isAudioOnly: Boolean,
    val isVideoOnly: Boolean
)

data class LinkDetails(
    val url: String,
    val title: String,
    val thumbnailUrl: String,
    val duration: String,
    val durationSeconds: Int = 0,
    val allFormats: List<FormatDetail>,
    val qualities: List<String> = emptyList()
)

data class DownloadProgressState(
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val speed: String = "",
    val eta: String = "",
    val stage: String = "Downloading..."
)

data class LinkAnalyzerState(
    val urlInput: String = "",
    val isAnalyzing: Boolean = false,
    val linkDetails: LinkDetails? = null,
    val selectedCategory: String = "Video (Full)",
    val selectedQuality: String = "",
    val enableTrimming: Boolean = false,
    val startTime: String = "00:00:00",
    val endTime: String = "00:05:00",
    val downloadProgress: DownloadProgressState = DownloadProgressState(),
    val errorMessage: String? = null,
    val downloadFinished: Boolean = false,
    val playlistMode: Boolean = false,
    val downloadThumbnail: Boolean = false,
    val speedLimitKB: Int = 0,
    val downloadQueue: List<String> = emptyList(),
    val isProcessingQueue: Boolean = false,
    val updateAvailable: Boolean = false,
    val updateMessage: String = ""
)

val CATEGORIES = listOf("Video (Full)", "Audio Only (MP3)", "Video-Only (No Sound)")

class MainViewModel(
    private val repository: DownloadRepository,
    private val workManager: WorkManager
) : ViewModel() {

    val historyState: StateFlow<List<DownloadHistory>> = repository.allDownloads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _analyzerState = MutableStateFlow(LinkAnalyzerState())
    val analyzerState: StateFlow<LinkAnalyzerState> = _analyzerState.asStateFlow()

    fun updateUrl(url: String) {
        _analyzerState.update { it.copy(urlInput = url) }
    }

    fun analyzeLink() {
        if (_analyzerState.value.urlInput.isBlank()) return
        
        _analyzerState.update { it.copy(isAnalyzing = true, linkDetails = null, errorMessage = null) }
        viewModelScope.launch {
            try {
                val url = _analyzerState.value.urlInput
                val videoInfo = withContext(Dispatchers.IO) {
                    val request = YoutubeDLRequest(url)
                    request.addOption("--no-playlist")
                    YoutubeDL.getInstance().getInfo(request)
                }

                val details = LinkDetails(
                    url = url,
                    title = videoInfo.title ?: "Unknown Video",
                    thumbnailUrl = videoInfo.thumbnail ?: "https://images.unsplash.com/photo-1611162617474-5b21e879e113?q=80&w=1000&auto=format&fit=crop",
                    duration = formatDuration(videoInfo.duration),
                    durationSeconds = videoInfo.duration.coerceAtLeast(0),
                    allFormats = videoInfo.formats?.map { format ->
                        FormatDetail(
                            id = format.formatId ?: "",
                            note = format.formatNote ?: format.format ?: "Unknown",
                            ext = format.ext ?: "",
                            isAudioOnly = format.vcodec == "none",
                            isVideoOnly = format.acodec == "none"
                        )
                    } ?: emptyList()
                )

                val initialQualities = getQualitiesForCategory(details.allFormats, _analyzerState.value.selectedCategory)
                
                val fullFormattedDuration = String.format("%02d:%02d:%02d", 
                    videoInfo.duration / 3600, 
                    (videoInfo.duration % 3600) / 60, 
                    videoInfo.duration % 60
                )

                _analyzerState.update { 
                    it.copy(
                        isAnalyzing = false,
                        linkDetails = details.copy(qualities = initialQualities),
                        selectedQuality = initialQualities.firstOrNull() ?: "Best",
                        downloadFinished = false,
                        endTime = fullFormattedDuration
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _analyzerState.update { it.copy(isAnalyzing = false, errorMessage = "Failed to analyze link: ${e.message}") }
            }
        }
    }

    private fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "00:00"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format("%02d:%02d:%02d", h, m, s)
        } else {
            String.format("%02d:%02d", m, s)
        }
    }

    fun updateTitle(newTitle: String) {
        _analyzerState.update { current ->
            current.copy(
                linkDetails = current.linkDetails?.copy(title = newTitle)
            )
        }
    }

    fun updateCategory(category: String) {
        _analyzerState.update { state ->
            val details = state.linkDetails
            if (details != null) {
                val newQualities = getQualitiesForCategory(details.allFormats, category)
                state.copy(
                    selectedCategory = category,
                    linkDetails = details.copy(qualities = newQualities),
                    selectedQuality = newQualities.firstOrNull() ?: "Best"
                )
            } else {
                state.copy(selectedCategory = category)
            }
        }
    }

    private fun getQualitiesForCategory(formats: List<FormatDetail>, category: String): List<String> {
        return when {
            category.contains("Audio") -> {
                formats.filter { it.isAudioOnly }
                    .map { format ->
                        val bitrate = format.note.filter { it.isDigit() }.toIntOrNull() ?: 0
                        if (bitrate > 0) "${bitrate}kbps" else "Standard Audio"
                    }
                    .distinct()
                    .sortedByDescending { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            }
            else -> {
                val standardResolutions = listOf("144p", "240p", "360p", "480p", "720p", "1080p", "1440p", "2160p")
                formats.filter { !it.isAudioOnly && it.ext.lowercase() == "mp4" }
                    .filter { format -> 
                        standardResolutions.any { res -> format.note.contains(res, ignoreCase = true) } || 
                        format.note.contains("best", ignoreCase = true) || 
                        format.note.contains("quality", ignoreCase = true)
                    }
                    .map { it.note }
                    .distinct()
                    .sortedByDescending { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            }
        }.ifEmpty { listOf("Best (mp4)") }
    }

    fun updateQuality(quality: String) {
        _analyzerState.update { it.copy(selectedQuality = quality) }
    }

    fun toggleTrimming(enabled: Boolean) {
        _analyzerState.update { it.copy(enableTrimming = enabled) }
    }

    fun updateStartTime(time: String) {
        _analyzerState.update { it.copy(startTime = time) }
    }

    fun updateEndTime(time: String) {
        _analyzerState.update { it.copy(endTime = time) }
    }

    fun startDownload(savePath: String): UUID? {
        val state = _analyzerState.value
        val details = state.linkDetails ?: return null
        
        // Find format ID
        val selectedFormat = details.allFormats.find { 
            it.note == state.selectedQuality
        }?.id ?: "best"

        val inputData = Data.Builder()
            .putString("url", details.url)
            .putString("title", details.title)
            .putString("formatId", selectedFormat)
            .putString("category", state.selectedCategory)
            .putBoolean("enableTrimming", state.enableTrimming)
            .putString("startTime", state.startTime)
            .putString("endTime", state.endTime)
            .putBoolean("playlistMode", state.playlistMode)
            .putBoolean("downloadThumbnail", state.downloadThumbnail)
            .putInt("speedLimitKB", state.speedLimitKB)
            .build()

        val downloadRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(inputData)
            .addTag("download_${details.url}")
            .build()

        workManager.enqueue(downloadRequest)

        viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(downloadRequest.id).collect { workInfo ->
                if (workInfo != null) {
                    val rawProgress = workInfo.progress.getFloat("progress", -1f)
                    val speed = workInfo.progress.getString("speed") ?: ""
                    val eta = workInfo.progress.getString("eta") ?: ""
                    val stage = workInfo.progress.getString("stage") ?: "Connecting..."

                    _analyzerState.update { curr ->
                        curr.copy(
                            downloadProgress = curr.downloadProgress.copy(
                                isDownloading = workInfo.state == WorkInfo.State.RUNNING || workInfo.state == WorkInfo.State.ENQUEUED,
                                progress = if (rawProgress < 0f) -1f else rawProgress / 100f,
                                speed = speed,
                                eta = eta,
                                stage = stage
                            )
                        )
                    }

                    if (workInfo.state == WorkInfo.State.SUCCEEDED || workInfo.state == WorkInfo.State.FAILED) {
                        _analyzerState.update { 
                            it.copy(
                                downloadProgress = DownloadProgressState(isDownloading = false),
                                downloadFinished = workInfo.state == WorkInfo.State.SUCCEEDED
                            )
                        }
                    }
                }
            }
        }
        return downloadRequest.id
    }

    fun retryDownload(url: String) {
        _analyzerState.update { it.copy(urlInput = url) }
        analyzeLink()
    }

    fun dismissDownloadFinished() {
        _analyzerState.update { 
            it.copy(
                downloadFinished = false,
                linkDetails = null,
                isAnalyzing = false,
                downloadProgress = DownloadProgressState()
            )
        }
    }

    fun cancelDownload() {
        val url = _analyzerState.value.linkDetails?.url ?: return
        workManager.cancelAllWorkByTag("download_$url")
        _analyzerState.update { 
            it.copy(
                downloadProgress = DownloadProgressState(isDownloading = false),
                downloadFinished = false
            )
        }
    }
    
    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // === NEW FEATURES ===

    fun togglePlaylistMode(enabled: Boolean) {
        _analyzerState.update { it.copy(playlistMode = enabled) }
    }

    fun toggleThumbnailDownload(enabled: Boolean) {
        _analyzerState.update { it.copy(downloadThumbnail = enabled) }
    }

    fun updateSpeedLimit(kb: Int) {
        _analyzerState.update { it.copy(speedLimitKB = kb) }
    }

    fun addToQueue() {
        val state = _analyzerState.value
        val details = state.linkDetails ?: return
        
        val selectedFormat = details.allFormats.find { 
            it.note == state.selectedQuality
        }?.id ?: "best"

        val queueItem = "${details.url}|${details.title}|${state.selectedCategory}|$selectedFormat|${state.enableTrimming}|${state.startTime}|${state.endTime}"
        
        _analyzerState.update { 
            it.copy(downloadQueue = it.downloadQueue + queueItem)
        }
    }

    fun processQueue() {
        val state = _analyzerState.value
        if (state.downloadQueue.isEmpty()) return
        if (state.isProcessingQueue) return
        
        _analyzerState.update { it.copy(isProcessingQueue = true) }
        
        viewModelScope.launch {
            while (true) {
                val current = _analyzerState.value
                if (current.downloadQueue.isEmpty()) {
                    _analyzerState.update { it.copy(isProcessingQueue = false) }
                    break
                }
                
                val item = current.downloadQueue.first()
                val parts = item.split("|")
                if (parts.size < 7) {
                    _analyzerState.update { it.copy(downloadQueue = current.downloadQueue.drop(1)) }
                    continue
                }
                
                val url = parts[0]
                val title = parts[1]
                val category = parts[2]
                val formatId = parts[3]
                val trimEnabled = parts[4] == "true"
                val startTime = parts[5]
                val endTime = parts[6]

                _analyzerState.update { curr ->
                    curr.copy(
                        urlInput = url,
                        linkDetails = curr.linkDetails?.copy(url = url, title = title),
                        selectedCategory = category,
                        selectedQuality = formatId,
                        enableTrimming = trimEnabled,
                        startTime = startTime,
                        endTime = endTime,
                        downloadProgress = DownloadProgressState(isDownloading = false, progress = 0f, speed = "", eta = "")
                    )
                }
                
                _analyzerState.update { it.copy(downloadQueue = it.downloadQueue.drop(1)) }
                
                // Trigger the download and await completion before moving to next item
                val requestId = startDownload("")
                if (requestId != null) {
                    workManager.getWorkInfoByIdFlow(requestId).first { workInfo ->
                        workInfo != null && workInfo.state.isFinished
                    }
                }
            }
        }
    }

    fun checkForUpdates(context: Context) {
        viewModelScope.launch {
            try {
                _analyzerState.update { it.copy(updateMessage = "Checking for updates...") }
                val (updated, message) = com.mdownloader.util.UpdateChecker.checkAndUpdate(context)
                _analyzerState.update { 
                    it.copy(updateAvailable = updated, updateMessage = message)
                }
            } catch (e: Exception) {
                _analyzerState.update { 
                    it.copy(updateMessage = "Update check failed: ${e.message}")
                }
            }
        }
    }
}
