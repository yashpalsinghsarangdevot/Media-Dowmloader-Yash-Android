package com.mdownloader.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ManualScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text("User Manual", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        ManualStep(number = 1, title = "Analyze", description = "Paste the video or audio URL into the Link Analyzer text field and press 'ANALYZE LINK'. We will parse the content available on that page.")
        ManualStep(number = 2, title = "Select Extraction Category", description = "Choose what part of the media you wish to extract. Options include full video with audio, audio-only as MP3, or video without sound.")
        ManualStep(number = 3, title = "Select Quality", description = "A list of available resolutions or bitrates will populate. Select the desired quality.")
        ManualStep(number = 4, title = "(Optional) Trim", description = "For Audio downloads, you can enable precision trimming and specify the start and end timestamp in HH:MM:SS format to download only a snippet.")
        ManualStep(number = 5, title = "Extract & Track", description = "Press 'DOWNLOAD NOW'. You can track progress in real-time. Finished files appear in the Download History tab.")

        Spacer(modifier = Modifier.height(32.dp))
        Text(
            "Note: Content copyright rules abide. You must only download media that you own or have permission to reproduce.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ManualStep(number: Int, title: String, description: String) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = "Step $number: $title",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
