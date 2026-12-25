package com.mdownloader.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mdownloader.viewmodel.CATEGORIES
import com.mdownloader.viewmodel.LinkAnalyzerState
import com.mdownloader.viewmodel.LinkDetails
import com.mdownloader.viewmodel.MainViewModel

@Composable
fun AnalyzerScreen(viewModel: MainViewModel) {
    val state by viewModel.analyzerState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Link Input Section
        OutlinedTextField(
            value = state.urlInput,
            onValueChange = viewModel::updateUrl,
            label = { Text("Paste Video/Audio Link") },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                focusedBorderColor = MaterialTheme.colorScheme.primary
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { viewModel.analyzeLink() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.Black
            ),
            enabled = state.urlInput.isNotBlank() && !state.isAnalyzing && !state.downloadProgress.isDownloading
        ) {
            if (state.isAnalyzing) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("ANALYZING...", fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ANALYZE LINK", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Error Message
        state.errorMessage?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        
        if (state.downloadFinished) {
            AlertDialog(
                onDismissRequest = viewModel::dismissDownloadFinished,
                title = { Text("Download Completed", fontWeight = FontWeight.Bold) },
                text = { Text("Your file has been saved. You can find it in the 'Download History' tab or your Downloads folder.") },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissDownloadFinished) {
                        Text("OK", fontWeight = FontWeight.Bold)
                    }
                },
                icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp)) },
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Analysis Results
        if (state.linkDetails != null) {
            AnalysisResultSection(state, viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisResultSection(state: LinkAnalyzerState, viewModel: MainViewModel) {
    val details = state.linkDetails!!

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, com.mdownloader.ui.theme.BorderWhite5)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Thumbnail Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = details.thumbnailUrl,
                    contentDescription = "Thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Duration Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(details.duration, color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title Editing
            OutlinedTextField(
                value = details.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("File Title") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Category Selector
            var categoryExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = !categoryExpanded }
            ) {
                OutlinedTextField(
                    readOnly = true,
                    value = state.selectedCategory,
                    onValueChange = { },
                    label = { Text("Extraction Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
                    CATEGORIES.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category) },
                            onClick = {
                                viewModel.updateCategory(category)
                                categoryExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quality Selector
            var qualityExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = qualityExpanded,
                onExpandedChange = { qualityExpanded = !qualityExpanded }
            ) {
                OutlinedTextField(
                    readOnly = true,
                    value = state.selectedQuality,
                    onValueChange = { },
                    label = { Text("Quality") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = qualityExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                ExposedDropdownMenu(
                    expanded = qualityExpanded,
                    onDismissRequest = { qualityExpanded = false }
                ) {
                    details.qualities.forEach { quality ->
                        DropdownMenuItem(
                            text = { Text(quality) },
                            onClick = {
                                viewModel.updateQuality(quality)
                                qualityExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Precision Trimming (Only for Audio)
            if (state.selectedCategory.contains("Audio")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.enableTrimming,
                        onCheckedChange = viewModel::toggleTrimming
                    )
                    Text("Enable Precision Trimming")
                }

                if (state.enableTrimming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedTextField(
                            value = state.startTime,
                            onValueChange = viewModel::updateStartTime,
                            label = { Text("Start Time") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        OutlinedTextField(
                            value = state.endTime,
                            onValueChange = viewModel::updateEndTime,
                            label = { Text("End Time") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = com.mdownloader.ui.theme.BorderWhite10,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Playlist mode toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.playlistMode,
                    onCheckedChange = viewModel::togglePlaylistMode
                )
                Text("Playlist Mode (download entire playlist)")
            }

            // Thumbnail download toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.downloadThumbnail,
                    onCheckedChange = viewModel::toggleThumbnailDownload
                )
                Text("Download Thumbnail")
            }

            // Speed limit input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Speed Limit (KB/s, 0=unlimited):", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = if (state.speedLimitKB == 0) "" else state.speedLimitKB.toString(),
                    onValueChange = { viewModel.updateSpeedLimit(it.toIntOrNull() ?: 0) },
                    modifier = Modifier.width(80.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp)
                )
            }

            // Queue buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::addToQueue,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Add to Queue")
                }
                Button(
                    onClick = viewModel::processQueue,
                    modifier = Modifier.weight(1f),
                    enabled = state.downloadQueue.isNotEmpty() && !state.isProcessingQueue
                ) {
                    Text(if (state.isProcessingQueue) "Processing..." else "Process Queue (${state.downloadQueue.size})")
                }
            }

            // Update check button
            OutlinedButton(
                onClick = viewModel::checkForUpdates,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.updateMessage.isNotEmpty()) state.updateMessage else "Check for Updates")
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Download Section
            if (state.downloadProgress.isDownloading) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Downloading... ${(state.downloadProgress.progress * 100).toInt()}%")
                        TextButton(onClick = viewModel::cancelDownload) {
                            Text("CANCEL", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { state.downloadProgress.progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ETA: ${state.downloadProgress.eta}", style = MaterialTheme.typography.bodySmall)
                        Text(state.downloadProgress.speed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.startDownload("") },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("DOWNLOAD NOW", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
