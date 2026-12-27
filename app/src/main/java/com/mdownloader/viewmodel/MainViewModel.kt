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
import com.mdownloader.util.MediaUtils
import com.mdownloader.util.QualityOption
import com.mdownloader.util.VideoFormatInfo
import com.mdownloader.worker.DownloadWorker
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class QueueItem(
    val url: String,
    val title: String,
    val category: String,
    val formatSelector: String,
    val selectedHeight: Int,
    val audioBitrate: Int,
    val enableTrimming: Boolean,
    val startTime: String,
    val endTime: String,
    val playlistMode: Boolean,
    val downloadThumbnail: Boolean,
    val speedLimitKB: Int
)

data class LinkDetails(
    val url: String,
    val title: String,
    val thumbnailUrl: String,
    val duration: String,
    val durationSeconds: Int = 0,
    val allFormats: List<VideoFormatInfo>,
    val qualities: List<QualityOption> = emptyList()
)

data class DownloadProgressState(
    val isDownloading: Boolean = false,
    val progress: Float = -1f,
    val speed: String = "",
    val eta: String = "",
    val stage: String = "Connecting..."
)

data class LinkAnalyzerState(
    val urlInput: String = "",
    val isAnalyzing: Boolean = false,
    val linkDetails: LinkDetails? = null,
    val selectedCategory: String = "Video (Full)",
    val selectedQuality: QualityOption? = null,
    val enableTrimming: Boolean = false,
    val startTime: String = "00:00:00",
    val endTime: String = "00:05:00",
    val downloadProgress: DownloadProgressState = DownloadProgressState(),
    val errorMessage: String? = null,
    val downloadFinished: Boolean = false,
    val playlistMode: Boolean = false,
    val downloadThumbnail: Boolean = false,
    val speedLimitKB: Int = 0,
    val downloadQueue: List<QueueItem> = emptyList(),
    val isProcessingQueue: Boolean = false,
    val updateAvailable: Boolean = false,
    val updateMessage: String = ""
)

val CATEGORIES = listOf("Video (Full)", "Audio Only (MP3)", "Video-Only (No Sound)")

class MainViewModel(
    private val repository: DownloadRepository,
    private val workManager: WorkManager,
    private val ensureEngineReady: suspend () -> Unit = {}
) : ViewModel() {

    val historyState: StateFlow<List<DownloadHistory>> = repository.allDownloads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _analyzerState = MutableStateFlow(LinkAnalyzerState())
    val analyzerState: StateFlow<LinkAnalyzerState> = _analyzerState.asStateFlow()

    private var analyzeJob: Job? = null
    private var activeObserverJob: Job? = null
    private var queueJob: Job? = null
    private var activeWorkId: UUID? = null

    fun updateUrl(url: String) {
        _analyzerState.update { it.copy(urlInput = url) }
    }

    fun analyzeLink() {
        val rawInput = _analyzerState.value.urlInput.trim()
        if (rawInput.isBlank() || _analyzerState.value.isProcessingQueue) return
        val url = MediaUtils.extractFirstUrl(rawInput) ?: rawInput

        analyzeJob?.cancel()
        _analyzerState.update {
            it.copy(
                urlInput = url,
                isAnalyzing = true,
                linkDetails = null,
                errorMessage = null,
                enableTrimming = false,
                startTime = "00:00:00"
            )
        }

        analyzeJob = viewModelScope.launch {
            try {
                val videoInfo = withContext(Dispatchers.IO) {
                    ensureEngineReady()
                    val request = YoutubeDLRequest(url)
                    request.addOption("--no-playlist")
                    YoutubeDL.getInstance().getInfo(request)
                }

                val safeDuration = videoInfo.duration.coerceAtLeast(0)
                val parsedFormats = videoInfo.formats?.map { format ->
                    VideoFormatInfo(
                        formatId = format.formatId ?: "",
                        height = format.height.coerceAtLeast(0),
                        fps = format.fps.coerceAtLeast(0),
                        abr = format.abr.coerceAtLeast(0),
                        vcodec = format.vcodec ?: "",
                        acodec = format.acodec ?: "",
                        ext = format.ext ?: "",
                        note = format.formatNote ?: format.format ?: ""
                    )
                } ?: emptyList()

                val currentCategory = _analyzerState.value.selectedCategory
                val initialQualities = MediaUtils.buildQualityOptions(parsedFormats, currentCategory)
                val fullFormattedDuration = MediaUtils.formatSecondsToHHMMSS(safeDuration)

                val details = LinkDetails(
                    url = url,
                    title = videoInfo.title?.takeIf { it.isNotBlank() } ?: "Unknown Video",
                    thumbnailUrl = videoInfo.thumbnail?.takeIf { it.isNotBlank() } ?: "",
                    duration = MediaUtils.formatDuration(safeDuration),
                    durationSeconds = safeDuration,
                    allFormats = parsedFormats,
                    qualities = initialQualities
                )

                _analyzerState.update {
                    it.copy(
                        isAnalyzing = false,
                        linkDetails = details,
                        selectedQuality = initialQualities.firstOrNull(),
                        downloadFinished = false,
                        enableTrimming = false,
                        startTime = "00:00:00",
                        endTime = fullFormattedDuration
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                _analyzerState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Failed to analyze link: ${e.message ?: "Unknown error"}"
                    )
                }
            }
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
                val newQualities = MediaUtils.buildQualityOptions(details.allFormats, category)
                state.copy(
                    selectedCategory = category,
                    linkDetails = details.copy(qualities = newQualities),
                    selectedQuality = newQualities.firstOrNull()
                )
            } else {
                state.copy(selectedCategory = category)
            }
        }
    }

    fun updateQuality(quality: QualityOption) {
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

    private fun buildCurrentQueueItem(): QueueItem? {
        val state = _analyzerState.value
        val details = state.linkDetails ?: return null
        val selected = state.selectedQuality ?: details.qualities.firstOrNull()
        val formatSelector = selected?.formatSelector
            ?: MediaUtils.buildPlaylistFormatSelector(state.selectedCategory, 0)
        val audioBitrate = if (state.selectedCategory.contains("Audio", ignoreCase = true)) {
            (selected?.abr ?: 320).takeIf { it > 0 } ?: 320
        } else {
            320
        }

        return QueueItem(
            url = details.url,
            title = details.title.ifBlank { "media" },
            category = state.selectedCategory,
            formatSelector = formatSelector,
            selectedHeight = selected?.height ?: 0,
            audioBitrate = audioBitrate,
            enableTrimming = state.enableTrimming,
            startTime = state.startTime,
            endTime = state.endTime,
            playlistMode = state.playlistMode,
            downloadThumbnail = state.downloadThumbnail,
            speedLimitKB = state.speedLimitKB
        )
    }

    fun startDownload(): UUID? {
        val state = _analyzerState.value
        if (state.downloadProgress.isDownloading || state.isProcessingQueue) return null
        val item = buildCurrentQueueItem() ?: return null

        if (item.enableTrimming && !MediaUtils.isValidTrimRange(item.startTime, item.endTime)) {
            _analyzerState.update {
                it.copy(errorMessage = "End time must be after start time to trim.")
            }
            return null
        }

        _analyzerState.update { it.copy(errorMessage = null, downloadFinished = false) }
        val requestId = enqueueWorkForItem(item)
        activeObserverJob?.cancel()
        activeObserverJob = viewModelScope.launch {
            observeWorkUntilFinished(requestId, suppressFinishDialog = false)
        }
        return requestId
    }

    private fun enqueueWorkForItem(item: QueueItem): UUID {
        val inputData = Data.Builder()
            .putString("url", item.url)
            .putString("title", item.title)
            .putString("formatSelector", item.formatSelector)
            .putInt("selectedHeight", item.selectedHeight)
            .putInt("audioBitrate", item.audioBitrate)
            .putString("category", item.category)
            .putBoolean("enableTrimming", item.enableTrimming)
            .putString("startTime", item.startTime)
            .putString("endTime", item.endTime)
            .putBoolean("playlistMode", item.playlistMode)
            .putBoolean("downloadThumbnail", item.downloadThumbnail)
            .putInt("speedLimitKB", item.speedLimitKB)
            .build()

        val downloadRequest = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(inputData)
            .addTag("mdownloader_download")
            .build()

        activeWorkId = downloadRequest.id
        _analyzerState.update {
            it.copy(
                downloadProgress = DownloadProgressState(
                    isDownloading = true,
                    progress = -1f,
                    speed = "",
                    eta = "",
                    stage = "Starting..."
                )
            )
        }
        workManager.enqueue(downloadRequest)
        return downloadRequest.id
    }

    private suspend fun observeWorkUntilFinished(
        requestId: UUID,
        suppressFinishDialog: Boolean
    ): WorkInfo.State {
        var finalState = WorkInfo.State.CANCELLED
        workManager.getWorkInfoByIdFlow(requestId)
            .transformWhile { info ->
                emit(info)
                info == null || !info.state.isFinished
            }
            .collect { workInfo ->
                if (workInfo != null) {
                    val rawProgress = workInfo.progress.getFloat("progress", -1f)
                    val speed = workInfo.progress.getString("speed") ?: ""
                    val eta = workInfo.progress.getString("eta") ?: ""
                    val stage = workInfo.progress.getString("stage") ?: "Connecting..."

                    if (!workInfo.state.isFinished) {
                        _analyzerState.update { curr ->
                            curr.copy(
                                downloadProgress = curr.downloadProgress.copy(
                                    isDownloading = true,
                                    progress = if (rawProgress < 0f) -1f else rawProgress / 100f,
                                    speed = speed,
                                    eta = eta,
                                    stage = stage
                                )
                            )
                        }
                    } else {
                        finalState = workInfo.state
                        if (activeWorkId == requestId) activeWorkId = null
                        val workerError = if (workInfo.state == WorkInfo.State.FAILED) {
                            workInfo.outputData.getString("error") ?: "Download failed. Check History for details."
                        } else {
                            null
                        }
                        _analyzerState.update { curr ->
                            curr.copy(
                                downloadProgress = DownloadProgressState(isDownloading = false),
                                downloadFinished = !suppressFinishDialog && workInfo.state == WorkInfo.State.SUCCEEDED,
                                errorMessage = workerError ?: curr.errorMessage
                            )
                        }
                    }
                }
            }
        return finalState
    }

    fun retryDownload(url: String) {
        if (_analyzerState.value.downloadProgress.isDownloading || _analyzerState.value.isProcessingQueue) return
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
        queueJob?.cancel()
        queueJob = null
        activeObserverJob?.cancel()
        activeObserverJob = null

        activeWorkId?.let { workId ->
            workManager.cancelWorkById(workId)
        }
        activeWorkId = null

        _analyzerState.update {
            it.copy(
                downloadProgress = DownloadProgressState(isDownloading = false),
                isProcessingQueue = false,
                downloadFinished = false
            )
        }
    }

    fun deleteHistoryItem(id: Int) {
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun togglePlaylistMode(enabled: Boolean) {
        _analyzerState.update { it.copy(playlistMode = enabled) }
    }

    fun toggleThumbnailDownload(enabled: Boolean) {
        _analyzerState.update { it.copy(downloadThumbnail = enabled) }
    }

    fun updateSpeedLimit(kb: Int) {
        _analyzerState.update { it.copy(speedLimitKB = kb.coerceIn(0, 9_999_999)) }
    }

    fun addToQueue() {
        val item = buildCurrentQueueItem() ?: return
        if (item.enableTrimming && !MediaUtils.isValidTrimRange(item.startTime, item.endTime)) {
            _analyzerState.update {
                it.copy(errorMessage = "End time must be after start time to add trimmed clip to queue.")
            }
            return
        }
        _analyzerState.update {
            it.copy(
                errorMessage = null,
                downloadQueue = it.downloadQueue + item
            )
        }
    }

    fun clearQueue() {
        if (_analyzerState.value.isProcessingQueue) return
        _analyzerState.update { it.copy(downloadQueue = emptyList()) }
    }

    fun processQueue() {
        val state = _analyzerState.value
        if (state.downloadQueue.isEmpty() || state.isProcessingQueue || state.downloadProgress.isDownloading) {
            return
        }

        _analyzerState.update {
            it.copy(isProcessingQueue = true, errorMessage = null, downloadFinished = false)
        }

        queueJob = viewModelScope.launch {
            var anySucceeded = false
            try {
                while (true) {
                    val currentQueue = _analyzerState.value.downloadQueue
                    if (currentQueue.isEmpty()) break

                    val item = currentQueue.first()
                    _analyzerState.update { it.copy(downloadQueue = it.downloadQueue.drop(1)) }

                    val requestId = enqueueWorkForItem(item)
                    val resultState = observeWorkUntilFinished(requestId, suppressFinishDialog = true)
                    if (resultState == WorkInfo.State.SUCCEEDED) {
                        anySucceeded = true
                    }
                }
                _analyzerState.update {
                    it.copy(
                        isProcessingQueue = false,
                        downloadFinished = anySucceeded
                    )
                }
            } catch (e: CancellationException) {
                _analyzerState.update { it.copy(isProcessingQueue = false) }
                throw e
            } finally {
                queueJob = null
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

    fun clearUpdateMessage() {
        _analyzerState.update { it.copy(updateMessage = "") }
    }
}
