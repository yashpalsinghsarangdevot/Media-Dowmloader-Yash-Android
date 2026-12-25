package com.mdownloader

import android.app.Application
import androidx.room.Room
import com.mdownloader.data.AppDatabase
import com.mdownloader.data.DownloadRepository
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.UpdateChannel
import com.yausername.ffmpeg.FFmpeg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MediaDownloaderApp : Application() {
    val database by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "downloads.db").build()
    }
    val repository by lazy {
        DownloadRepository(database.downloadDao())
    }

    override fun onCreate() {
        super.onCreate()
        val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
            
            // Periodically update youtube-dl binary to stay compatible with YouTube changes
            applicationScope.launch {
                try {
                    YoutubeDL.getInstance().updateYoutubeDL(this@MediaDownloaderApp, UpdateChannel.STABLE)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
