package com.mdownloader.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.UpdateChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object UpdateChecker {
    
    /**
     * Check for and apply yt-dlp updates.
     * Returns a pair of (wasUpdated, message).
     */
    suspend fun checkAndUpdate(context: Context): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            try {
                val updated = YoutubeDL.getInstance().updateYoutubeDL(context, UpdateChannel.STABLE)
                if (updated) {
                    Pair(true, "yt-dlp has been updated to the latest version!")
                } else {
                    Pair(false, "You are already on the latest yt-dlp version.")
                }
            } catch (e: Exception) {
                Pair(false, "Update check failed: ${e.message}")
            }
        }
    }
}
