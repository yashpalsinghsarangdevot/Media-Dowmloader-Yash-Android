package com.mdownloader

import android.app.Application
import android.content.Context
import com.mdownloader.data.AppDatabase
import com.mdownloader.data.DownloadRepository
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MediaDownloaderApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    val repository: DownloadRepository by lazy { DownloadRepository(database.downloadDao()) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initDeferred = CompletableDeferred<Result<Unit>>()
    private val updateMutex = Mutex()

    override fun onCreate() {
        super.onCreate()

        appScope.launch {
            val initResult = try {
                YoutubeDL.getInstance().init(this@MediaDownloaderApp)
                FFmpeg.getInstance().init(this@MediaDownloaderApp)
                Result.success(Unit)
            } catch (e: Throwable) {
                e.printStackTrace()
                Result.failure(e)
            }
            initDeferred.complete(initResult)

            if (initResult.isSuccess) {
                try {
                    updateYoutubeDLGuarded(force = false)
                } catch (e: Throwable) {
                    e.printStackTrace()
                }
            }
        }
    }

    suspend fun ensureInitialized(): Result<Unit> = initDeferred.await()

    suspend fun updateYoutubeDLGuarded(force: Boolean): YoutubeDL.UpdateStatus? {
        ensureInitialized().getOrThrow()
        return updateMutex.withLock {
            withContext(Dispatchers.IO) {
                val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val lastCheck = prefs.getLong(KEY_LAST_YTDLP_UPDATE_MS, 0L)
                if (!force && lastCheck > 0L && (now - lastCheck) < UPDATE_INTERVAL_MS) {
                    return@withContext YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE
                }
                val status = YoutubeDL.getInstance().updateYoutubeDL(
                    this@MediaDownloaderApp,
                    YoutubeDL.UpdateChannel._STABLE
                )
                prefs.edit().putLong(KEY_LAST_YTDLP_UPDATE_MS, now).apply()
                status
            }
        }
    }

    companion object {
        const val PREFS_NAME = "mdownloader_prefs"
        const val KEY_LAST_YTDLP_UPDATE_MS = "last_ytdlp_update_ms"
        const val KEY_DARK_THEME = "dark_theme_enabled"
        private const val UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L

        suspend fun ensureEngineReady(context: Context) {
            val app = context.applicationContext as? MediaDownloaderApp
            if (app != null) {
                app.ensureInitialized().getOrThrow()
            }
        }
    }
}
