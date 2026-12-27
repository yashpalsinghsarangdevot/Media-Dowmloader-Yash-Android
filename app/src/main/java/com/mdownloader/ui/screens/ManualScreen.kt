package com.mdownloader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdownloader.BuildConfig
import com.mdownloader.R
import com.mdownloader.ui.theme.LocalExtendedColors

@Composable
fun ManualScreen() {
    val uriHandler = LocalUriHandler.current
    val extendedColors = LocalExtendedColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "How to Use MDownloader v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        ManualStep(
            number = 1,
            title = "Paste or Share Any Link",
            description = "Tap the paste icon in the Download tab, or tap Share in YouTube, Instagram, TikTok, or X and pick MDownloader."
        )
        ManualStep(
            number = 2,
            title = "Pick Format & Quality",
            description = "Choose Video (Full) up to 4K, Audio Only (320/192/128 kbps MP3), or Video-Only, then select your preferred resolution or bitrate."
        )
        ManualStep(
            number = 3,
            title = "Fast Trim (Saves Data & Time)",
            description = "Toggle Fast Trim and enter Start & End times (HH:MM:SS) for Video or Audio. Only the selected section is downloaded — not the full video!"
        )
        ManualStep(
            number = 4,
            title = "Playlists, Queue & Speed Limit",
            description = "Open Advanced Options for Playlist Mode, Thumbnail Saver, or a custom KB/s speed limit. Use Add to Queue to batch multiple downloads."
        )
        ManualStep(
            number = 5,
            title = "Always Up to Date",
            description = "The extraction engine checks for updates daily. You can also tap the update icon in the top-right bar anytime if a site changes."
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Creator & Support Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, extendedColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Created by Yashpal Singh Sarangdevot",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "100% free, private, and ad-free. Files save to Downloads/MediaDownloader.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/yashpalsinghsarangdevot")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extendedColors.inputBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.github_logo),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://instagram.com/yashhpalsingh_sarangdevot")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extendedColors.inputBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.instagram_logo),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Instagram", maxLines = 1)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun ManualStep(number: Int, title: String, description: String) {
    val extendedColors = LocalExtendedColors.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, extendedColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "$number. $title",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
