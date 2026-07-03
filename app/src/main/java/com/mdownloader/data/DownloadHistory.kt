package com.mdownloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String, // e.g. "Video (Full)", "Audio Only (MP3)", "Video-Only (No Sound)"
    val status: String,   // e.g. "Finished", "Failed", "In Progress"
    val savePath: String,
    val url: String,
    val timestamp: Long = System.currentTimeMillis()
)
