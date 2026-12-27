package com.mdownloader.data

import kotlinx.coroutines.flow.Flow

class DownloadRepository(private val downloadDao: DownloadDao) {
    val allDownloads: Flow<List<DownloadHistory>> = downloadDao.getAllDownloads()

    suspend fun insert(download: DownloadHistory) = downloadDao.insertDownload(download)

    suspend fun deleteById(id: Int) = downloadDao.deleteById(id)

    suspend fun clearHistory() = downloadDao.clearHistory()
}
