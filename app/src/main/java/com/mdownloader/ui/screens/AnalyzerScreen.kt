package com.mdownloader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mdownloader.ui.theme.LocalExtendedColors
import com.mdownloader.util.MediaUtils
import com.mdownloader.util.QualityOption
import com.mdownloader.viewmodel.CATEGORIES
import com.mdownloader.viewmodel.LinkAnalyzerState
import com.mdownloader.viewmodel.LinkDetails
import com.mdownloader.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun AnalyzerScreen(
    viewModel: MainViewModel,
    onRequestDownload: (() -> Unit) -> Unit = { it() }
) {
    val state by viewModel.analyzerState.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current
    val extendedColors = LocalExtendedColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Link Input Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = state.urlInput,
                    onValueChange = viewModel::updateUrl,
                    label = { Text("Paste Video or Audio URL", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (state.urlInput.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateUrl("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        } else {
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.trim()?.let { pasted ->
                                    if (pasted.isNotEmpty()) {
                                        viewModel.updateUrl(MediaUtils.extractFirstUrl(pasted) ?: pasted)
                                    }
                                }
                            }) {
                                Icon(
                                    Icons.Default.ContentPaste,
                                    contentDescription = "Paste",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedBorderColor = extendedColors.inputBorder,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.analyzeLink() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    enabled = state.urlInput.isNotBlank() &&
                        !state.isAnalyzing &&
                        !state.downloadProgress.isDownloading &&
                        !state.isProcessingQueue
                ) {
                    if (state.isAnalyzing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("ANALYZING...", fontWeight = FontWeight.Bold, maxLines = 1)
                    } else {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ANALYZE LINK", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // Error Banner
        state.errorMessage?.let { error ->
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Download Finished Dialog
        if (state.downloadFinished) {
            AlertDialog(
                onDismissRequest = viewModel::dismissDownloadFinished,
                title = { Text("Download Saved", fontWeight = FontWeight.Bold) },
                text = { Text("Saved to Downloads/MediaDownloader and added to your History tab.") },
                confirmButton = {
                    Button(
                        onClick = viewModel::dismissDownloadFinished,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("DONE", fontWeight = FontWeight.Bold)
                    }
                },
                icon = {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = extendedColors.success,
                        modifier = Modifier.size(44.dp)
                    )
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.surface
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Analysis Results or Empty Hint
        val details = state.linkDetails
        if (details != null) {
            AnalysisResultSection(
                details = details,
                state = state,
                viewModel = viewModel,
                onRequestDownload = onRequestDownload
            )
        } else if (!state.isAnalyzing) {
            if (state.downloadQueue.isNotEmpty() || state.isProcessingQueue) {
                QueueControlsCard(
                    queueSize = state.downloadQueue.size,
                    isProcessingQueue = state.isProcessingQueue,
                    isDownloading = state.downloadProgress.isDownloading,
                    onProcessQueue = { onRequestDownload { viewModel.processQueue() } },
                    onClearQueue = viewModel::clearQueue
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Supports YouTube (4K), Instagram, TikTok, X, Reddit, SoundCloud & 1,000+ sites.\nTip: You can also tap Share in any app and pick MDownloader.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun QueueControlsCard(
    queueSize: Int,
    isProcessingQueue: Boolean,
    isDownloading: Boolean,
    onProcessQueue: () -> Unit,
    onClearQueue: () -> Unit
) {
    val extendedColors = LocalExtendedColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, extendedColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onProcessQueue,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                enabled = queueSize > 0 && !isProcessingQueue && !isDownloading
            ) {
                Text(
                    if (isProcessingQueue) "Running Queue..." else "Start Queue ($queueSize)",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (queueSize > 0 && !isProcessingQueue) {
                IconButton(onClick = onClearQueue) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Clear Queue",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisResultSection(
    details: LinkDetails,
    state: LinkAnalyzerState,
    viewModel: MainViewModel,
    onRequestDownload: (() -> Unit) -> Unit
) {
    var showAdvanced by remember { mutableStateOf(false) }
    val extendedColors = LocalExtendedColors.current
    val trimInvalid = state.enableTrimming && !MediaUtils.isValidTrimRange(state.startTime, state.endTime)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, extendedColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Thumbnail Preview (L3: clean themed placeholder when thumbnail URL is blank)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(extendedColors.thumbnailPlaceholderBg),
                contentAlignment = Alignment.Center
            ) {
                if (details.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = details.thumbnailUrl,
                        contentDescription = "Thumbnail",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = "No thumbnail available",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(48.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        details.duration,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Title Editing
            OutlinedTextField(
                value = details.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("File Title", maxLines = 1) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedBorderColor = extendedColors.inputBorder,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Responsive Format & Quality Pickers
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 420.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FormatDropdown(
                            selectedCategory = state.selectedCategory,
                            onSelect = viewModel::updateCategory,
                            modifier = Modifier.weight(1f)
                        )
                        QualityDropdown(
                            selectedQuality = state.selectedQuality,
                            qualities = details.qualities,
                            onSelect = viewModel::updateQuality,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FormatDropdown(
                            selectedCategory = state.selectedCategory,
                            onSelect = viewModel::updateCategory,
                            modifier = Modifier.fillMaxWidth()
                        )
                        QualityDropdown(
                            selectedQuality = state.selectedQuality,
                            qualities = details.qualities,
                            onSelect = viewModel::updateQuality,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Fast Section Trimming Card (Video & Audio)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        trimInvalid -> MaterialTheme.colorScheme.error
                        state.enableTrimming -> MaterialTheme.colorScheme.primary
                        else -> extendedColors.cardBorder
                    }
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleTrimming(!state.enableTrimming) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Fast Trim (Video & Audio)",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Downloads only your selected clip — saves data",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.enableTrimming,
                            onCheckedChange = viewModel::toggleTrimming
                        )
                    }

                    AnimatedVisibility(visible = state.enableTrimming) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val totalSec = details.durationSeconds
                            if (totalSec > 1) {
                                val startSec = MediaUtils.parseTimeToSeconds(state.startTime)
                                    .coerceIn(0, totalSec - 1)
                                val endSec = MediaUtils.parseTimeToSeconds(state.endTime)
                                    .coerceIn(startSec + 1, totalSec)
                                RangeSlider(
                                    value = startSec.toFloat()..endSec.toFloat(),
                                    onValueChange = { range ->
                                        val s = range.start.toInt().coerceIn(0, totalSec - 1)
                                        val e = range.endInclusive.toInt().coerceIn(s + 1, totalSec)
                                        viewModel.updateStartTime(MediaUtils.formatSecondsToHHMMSS(s))
                                        viewModel.updateEndTime(MediaUtils.formatSecondsToHHMMSS(e))
                                    },
                                    valueRange = 0f..totalSec.toFloat(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            TimeSegmentPicker(
                                label = "Start Time",
                                timeValue = state.startTime,
                                onTimeChange = viewModel::updateStartTime
                            )
                            TimeSegmentPicker(
                                label = "End Time",
                                timeValue = state.endTime,
                                onTimeChange = viewModel::updateEndTime
                            )

                            if (trimInvalid) {
                                Text(
                                    text = "End time must be after start time.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Collapsible Advanced Options (Playlist, Thumbnail, Speed Limit)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, extendedColors.cardBorder)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Advanced Options",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Advanced Options"
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Playlist Mode",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Checkbox(
                                    checked = state.playlistMode,
                                    onCheckedChange = viewModel::togglePlaylistMode
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Save Thumbnail",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Checkbox(
                                    checked = state.downloadThumbnail,
                                    onCheckedChange = viewModel::toggleThumbnailDownload
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Speed Limit (KB/s, 0=Max)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedTextField(
                                    value = if (state.speedLimitKB == 0) "" else state.speedLimitKB.toString(),
                                    onValueChange = { raw ->
                                        val digits = raw.filter { c -> c.isDigit() }.take(7)
                                        viewModel.updateSpeedLimit(digits.toIntOrNull() ?: 0)
                                    },
                                    placeholder = { Text("0") },
                                    modifier = Modifier.width(96.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = extendedColors.inputBorder,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Download Progress Card or Action Buttons
            if (state.downloadProgress.isDownloading) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.downloadProgress.stage,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (state.downloadProgress.progress >= 0f) {
                                Text(
                                    text = "${(state.downloadProgress.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (state.downloadProgress.progress < 0f) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = extendedColors.inputBorder
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { state.downloadProgress.progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = extendedColors.inputBorder
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val metaText = buildString {
                                if (state.downloadProgress.speed.isNotBlank()) append(state.downloadProgress.speed)
                                if (state.downloadProgress.eta.isNotBlank() && state.downloadProgress.eta != "--:--") {
                                    if (isNotEmpty()) append("  •  ")
                                    append("ETA ${state.downloadProgress.eta}")
                                }
                            }.ifBlank { "Starting download..." }

                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = viewModel::cancelDownload,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    "CANCEL",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = { onRequestDownload { viewModel.startDownload() } },
                    enabled = !trimInvalid && !state.isProcessingQueue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("DOWNLOAD NOW", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact Batch Queue Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = viewModel::addToQueue,
                        enabled = !trimInvalid,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extendedColors.inputBorder)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Queue", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (state.downloadQueue.isNotEmpty() || state.isProcessingQueue) {
                        FilledTonalButton(
                            onClick = { onRequestDownload { viewModel.processQueue() } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            enabled = state.downloadQueue.isNotEmpty() && !state.isProcessingQueue
                        ) {
                            Text(
                                if (state.isProcessingQueue) "Running..." else "Queue (${state.downloadQueue.size})",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.downloadQueue.isNotEmpty() && !state.isProcessingQueue) {
                            IconButton(onClick = viewModel::clearQueue) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Clear Queue",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormatDropdown(
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val extendedColors = LocalExtendedColors.current

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedCategory,
            onValueChange = {},
            label = { Text("Format", maxLines = 1) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedBorderColor = extendedColors.inputBorder,
                focusedBorderColor = MaterialTheme.colorScheme.primary
            )
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            CATEGORIES.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualityDropdown(
    selectedQuality: QualityOption?,
    qualities: List<QualityOption>,
    onSelect: (QualityOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val extendedColors = LocalExtendedColors.current

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedQuality?.label ?: "Best",
            onValueChange = {},
            label = { Text("Quality", maxLines = 1) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                .fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedBorderColor = extendedColors.inputBorder,
                focusedBorderColor = MaterialTheme.colorScheme.primary
            )
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            qualities.forEach { quality ->
                DropdownMenuItem(
                    text = { Text(quality.label) },
                    onClick = {
                        onSelect(quality)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TimeSegmentPicker(
    label: String,
    timeValue: String,
    onTimeChange: (String) -> Unit
) {
    val initialParts = remember { MediaUtils.splitTimeParts(timeValue) }
    var hText by remember { mutableStateOf(initialParts.first) }
    var mText by remember { mutableStateOf(initialParts.second) }
    var sText by remember { mutableStateOf(initialParts.third) }
    var lastEmitted by remember { mutableStateOf<String?>(timeValue) }

    // C3: Sync only when timeValue changes from an external source (e.g., RangeSlider or new video)
    LaunchedEffect(timeValue) {
        if (MediaUtils.shouldSyncTimePickerFromExternal(timeValue, lastEmitted)) {
            val (h, m, s) = MediaUtils.splitTimeParts(timeValue)
            hText = h
            mText = m
            sText = s
            lastEmitted = timeValue
        }
    }

    fun emitUpdated(h: String, m: String, s: String) {
        val hh = (h.toIntOrNull() ?: 0).coerceIn(0, 99)
        val mm = (m.toIntOrNull() ?: 0).coerceIn(0, 59)
        val ss = (s.toIntOrNull() ?: 0).coerceIn(0, 59)
        val formatted = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)
        lastEmitted = formatted
        onTimeChange(formatted)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TimeDigitBox(
                value = hText,
                hint = "HH",
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() }.take(2)
                    hText = clean
                    emitUpdated(clean, mText, sText)
                },
                onFocusLost = {
                    hText = (hText.toIntOrNull() ?: 0).coerceIn(0, 99).toString().padStart(2, '0')
                },
                modifier = Modifier.weight(1f)
            )
            Text(":", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            TimeDigitBox(
                value = mText,
                hint = "MM",
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() }.take(2)
                    mText = clean
                    emitUpdated(hText, clean, sText)
                },
                onFocusLost = {
                    mText = (mText.toIntOrNull() ?: 0).coerceIn(0, 59).toString().padStart(2, '0')
                },
                modifier = Modifier.weight(1f)
            )
            Text(":", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            TimeDigitBox(
                value = sText,
                hint = "SS",
                onValueChange = { raw ->
                    val clean = raw.filter { it.isDigit() }.take(2)
                    sText = clean
                    emitUpdated(hText, mText, clean)
                },
                onFocusLost = {
                    sText = (sText.toIntOrNull() ?: 0).coerceIn(0, 59).toString().padStart(2, '0')
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TimeDigitBox(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    onFocusLost: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalExtendedColors.current
    var hadFocus by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(hint, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = extendedColors.inputBorder,
            focusedBorderColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier.onFocusChanged { focusState ->
            if (hadFocus && !focusState.isFocused) {
                onFocusLost()
            }
            hadFocus = focusState.isFocused
        }
    )
}
