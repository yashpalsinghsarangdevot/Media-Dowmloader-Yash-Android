package com.mdownloader.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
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
                val status = YoutubeDL.getInstance().updateYoutubeDL(
                    context.applicationContext,
                    YoutubeDL.UpdateChannel._STABLE
                )
                when (status) {
                    YoutubeDL.UpdateStatus.DONE ->
                        Pair(true, "yt-dlp has been updated to the latest version!")
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ->
                        Pair(false, "You are already on the latest yt-dlp version.")
                    null ->
                        Pair(false, "Could not verify yt-dlp update status.")
                }
            } catch (e: Exception) {
                Pair(false, "Update check failed: ${e.message}")
            }
        }
    }
}
