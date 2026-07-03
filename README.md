# 📱 MDownloader (Android)

<p align="center">
  <b>MDownloader is a powerful, native Android media extraction engine.</b><br>
  It brings the full, unrestricted power of <code>yt-dlp</code> and <code>FFmpeg</code> directly to your mobile device, allowing you to download Ultra-HD videos and high-fidelity audio from 1000+ websites directly to your phone's gallery.
</p>

---

## ⚡ Key Features

*   **Native yt-dlp & FFmpeg Integration:** Does not rely on third-party APIs. It runs the extraction engine natively on your device for maximum speed and privacy.
*   **Share-to-Download:** Instantly start a download by tapping "Share" on any video in the YouTube, Instagram, or Twitter apps and selecting **MDownloader**.
*   **Background Processing:** Uses Android `WorkManager` to download massive 4K files silently in the background. You can close the app and your download will keep running!
*   **Modern Jetpack Compose UI:** A beautiful, buttery-smooth interface built completely with Kotlin and Jetpack Compose.
*   **Local History Tracking:** Uses a local `Room` Database to safely track your download history.

---

## 💻 System Requirements

* **Minimum Android Version:** Android 7.0 (API Level 24)
* **Target Android Version:** Android 15+ (API Level 36)
* **Permissions Required:** Storage Access (to save videos to Gallery) and Notifications (to track background downloads).

---

## 🛠️ Architecture & Tech Stack

This project is built using modern Android architecture guidelines:

*   **UI Toolkit:** Jetpack Compose & Material 3
*   **Concurrency:** Kotlin Coroutines & Flows
*   **Database:** Room Persistence Library
*   **Background Tasks:** WorkManager
*   **Media Engines:** `youtubedl-android` and `ffmpeg-kit-android`

---

## 🚀 How to Build from Source

1. Clone this repository.
2. Open the project in **Android Studio**.
3. Let Gradle sync and download the `youtubedl-android` and `ffmpeg-kit` dependencies (this may take a few minutes as they contain native binaries).
4. Click **Run** to deploy it to your Android device or emulator.

---

## 📥 Download APK
To download the pre-compiled, ready-to-use Android `.apk` file, visit the **Releases** tab on this GitHub repository!
