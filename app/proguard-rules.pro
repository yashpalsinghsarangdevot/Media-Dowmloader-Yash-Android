# Keep rules for R8 / ProGuard (Media Downloader Android)

# Keep youtubedl-android and Jackson JSON models (used via reflection for VideoInfo)
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**

# Keep FFmpegKit native bridge classes
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn com.arthenica.ffmpegkit.**

# Keep Room entities & DAOs
-keep class com.mdownloader.data.** { *; }

# Keep WorkManager DownloadWorker
-keep class com.mdownloader.worker.DownloadWorker { *; }

# Keep annotations and signatures for reflection
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
