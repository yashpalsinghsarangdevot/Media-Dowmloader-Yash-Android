package com.mdownloader.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import java.io.IOException

object MediaStorageHelper {

    fun mimeTypeForExtension(ext: String): String {
        return when (ext.lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus", "ogg" -> "audio/ogg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "application/octet-stream"
        }
    }

    /**
     * C1 & C2: Saves [sourceFile] into Downloads/MediaDownloader (or Downloads/MediaDownloader/[subDir]).
     * - API 29+: Uses MediaStore.Downloads with IS_PENDING = 1 -> buffered copy & byte verification -> IS_PENDING = 0.
     * - API 24-28: Copies via buffered stream loop (never FileChannel.transferTo) & triggers MediaScanner.
     * Returns a user-visible saved path string.
     */
    fun saveToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        subDir: String? = null
    ): String {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            throw IOException("Source file missing: ${sourceFile.absolutePath}")
        }

        val safeSubDir = subDir?.takeIf { it.isNotBlank() }?.let { MediaUtils.sanitizeFilename(it) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = if (safeSubDir != null) {
                "${Environment.DIRECTORY_DOWNLOADS}/MediaDownloader/$safeSubDir"
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/MediaDownloader"
            }

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Failed to create MediaStore entry for $displayName")

            try {
                val outputStream = resolver.openOutputStream(uri)
                    ?: throw IOException("Failed to open OutputStream for $uri")
                outputStream.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        MediaUtils.copyStreamVerified(input, out, sourceFile.length())
                    }
                }
                val finishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, finishValues, null, null)
                return "$relativePath/$displayName"
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = if (safeSubDir != null) {
                File(File(downloadsDir, "MediaDownloader"), safeSubDir)
            } else {
                File(downloadsDir, "MediaDownloader")
            }
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw IOException("Unable to create directory: ${targetDir.absolutePath}")
            }

            var destFile = File(targetDir, displayName)
            if (destFile.exists()) {
                val baseName = displayName.substringBeforeLast('.')
                val ext = displayName.substringAfterLast('.', "")
                var counter = 1
                while (destFile.exists()) {
                    val candidate = if (ext.isNotEmpty()) "${baseName}_$counter.$ext" else "${baseName}_$counter"
                    destFile = File(targetDir, candidate)
                    counter++
                }
            }

            MediaUtils.copyFileBuffered(sourceFile, destFile)
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null
            )
            return destFile.absolutePath
        }
    }
}
