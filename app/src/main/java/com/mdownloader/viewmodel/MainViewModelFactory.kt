package com.mdownloader.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.work.WorkManager
import com.mdownloader.data.DownloadRepository

class MainViewModelFactory(
    private val repository: DownloadRepository,
    private val workManager: WorkManager,
    private val ensureEngineReady: suspend () -> Unit = {}
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, workManager, ensureEngineReady) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
