<div align="center">

  <img src="./app/src/main/res/drawable/app_logo.png" width="140" alt="Media Downloader Android Logo" />

  <h1>📱 Media Downloader by Yash (Android)</h1>

  <p>
    <strong>Native On-Device 4K Video & 320kbps Audio Downloader for Android</strong><br />
    Powered by <code>youtubedl-android (yt-dlp)</code>, <code>FFmpegKit</code>, <code>Jetpack Compose</code>, and <code>WorkManager</code>.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Engine-yt--dlp%20%2B%20FFmpegKit-FF0000?style=for-the-badge" alt="yt-dlp + FFmpegKit" />
    <img src="https://img.shields.io/badge/CI%2FCD-GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white" alt="GitHub Actions" />
  </p>

  <p>
    <a href="#-key-features">Features</a> •
    <a href="#-download--install-apk">Install APK</a> •
    <a href="#-cloud-build-github-actions">Cloud Build</a> •
    <a href="#-architecture--tech-stack">Architecture</a> •
    <a href="#-looking-for-windows-pc">PC Version</a>
  </p>

</div>

---

## ✨ Key Features

| Feature | Description |
| :--- | :--- |
| 🔄 **Auto-Updating `yt-dlp`** | Automatically updates the on-device `yt-dlp` binary (`STABLE` channel) on app launch + manual **Check for Updates** button so downloads never break. |
| 📲 **Share-to-Download** | Tap **Share** in YouTube, Instagram, X, or any browser and pick **Media Downloader** to instantly analyze and download. |
| ⚡ **True Background Downloads** | Runs inside Android `WorkManager` with live progress notifications — close the app or lock your phone and downloads keep going. |
| 🎥 **4K Video & 320kbps MP3** | Full Video (with sound), Audio Only (320kbps MP3 via FFmpeg), and Video-Only extraction up to 2160p/4K. |
| ✂️ **Precision Video & Audio Trimming** | Trim exact `HH:MM:SS` segments for **both Video and Audio** using fast, lossless FFmpegKit cutting. |
| 📋 **Playlist Mode & Batch Queue** | Download full playlists or queue multiple links and process them sequentially in the background. |
| 🖼️ **Thumbnail Download** | Save high-resolution video thumbnails alongside your downloaded media. |
| 🚦 **Download Speed Limit** | Optional KB/s bandwidth cap to keep your mobile data or Wi-Fi responsive. |
| 🗂️ **Room History & One-Tap Retry** | Every download is saved in a local Room database with instant one-tap reload/retry. |
| 🛡️ **100% On-Device Privacy** | Zero external downloader servers or ads — all extraction happens locally on your phone. |

---

## 🌐 Supported Platforms (1,000+ Sites)

- **Video:** YouTube (Videos, Shorts, Playlists, 4K), Vimeo, Dailymotion, Twitch, BiliBili
- **Social Media:** Instagram (Reels, Stories, Posts), TikTok, Facebook, X (Twitter), Reddit, Pinterest
- **Audio:** SoundCloud, Bandcamp, Mixcloud, and more

---

## 📥 Download & Install APK

1. Open the **[Actions](../../actions)** tab (or **[Releases](../../releases)** tab) of this repository.
2. Click the latest green **Android Build (Cloud)** run and download **`debug-apk`** (ready to install) or a signed release APK from **Releases**.
3. Extract `app-debug.apk` and transfer it to your Android phone.
4. Tap the APK → allow *"Install from unknown sources"* if prompted → tap **Install**.

---

## ☁️ Cloud Build (GitHub Actions)

No Android Studio required! Every push to `main` automatically compiles the app in the cloud:

| Workflow | Trigger | Output |
| :--- | :--- | :--- |
| [android-build.yml](./.github/workflows/android-build.yml) | Push / PR to `main` or manual dispatch | `debug-apk` + `release-apk` artifacts |
| [android-release.yml](./.github/workflows/android-release.yml) | Push tag `v*` (e.g. `v1.0.0`) | Signed Release APK + Play Store AAB + GitHub Release |

See [CLOUD_BUILD_GUIDE.md](./CLOUD_BUILD_GUIDE.md) for signing secrets and release instructions.

---

## 🛠️ Architecture & Tech Stack

```text
com.mdownloader
├── MediaDownloaderApp.kt       # App init + automatic yt-dlp STABLE self-update
├── MainActivity.kt             # Navigation drawer, Share-Intent handler, Compose host
├── data/                       # Room Database (AppDatabase, DownloadDao, Repository)
├── viewmodel/                  # StateFlow-driven MainViewModel + Queue orchestrator
├── worker/                     # Foreground WorkManager DownloadWorker (yt-dlp + FFmpegKit)
├── util/                       # UpdateChecker for on-demand yt-dlp updates
└── ui/
    ├── screens/                # AnalyzerScreen, HistoryScreen, ManualScreen
    └── theme/                  # Material 3 dark design system
```

| Layer | Technology |
| :--- | :--- |
| **UI** | Jetpack Compose + Material 3 + Coil |
| **Async / State** | Kotlin Coroutines & StateFlow |
| **Database** | Room Persistence Library (KSP 2.3.6) |
| **Background Jobs** | AndroidX WorkManager |
| **Media Engines** | `io.github.junkfood02.youtubedl-android` (`0.18.1`) + `ffmpeg-kit-full` (`6.1.4`) |

---

## 💻 System Requirements

- **Minimum Android:** Android 7.0 (API 24)
- **Target SDK:** Android 15+ (API 36)
- **Permissions:** Storage access (saving to `Downloads/MediaDownloader`) & Notifications (background progress)

---

## 🚀 Build Locally (Optional)

```bash
git clone https://github.com/yashpalsinghsarangdevot/Media-Dowmloader-Yash-Android.git
cd "Media-Dowmloader-Yash-Android"
./gradlew assembleDebug
```
*(Or open the project directly in **Android Studio** and click **Run**.)*

---

## 🖥️ Looking for Windows PC?

Check out the desktop companion app with **4K/8K downloads, Spotify playlist support (`spotDL`), keyboard shortcuts, Dark/Light themes, and a portable `.exe`**!

👉 **[Media Downloader PC Repository](https://github.com/yashpalsinghsarangdevot/Media-Downloader-by-Yash)**

---

## 👤 Author & Support

<p align="left">
  <a href="https://github.com/yashpalsinghsarangdevot" target="_blank">
    <img src="./app/src/main/res/drawable/github_logo.png" width="26" align="center" alt="GitHub" /> <strong>GitHub</strong>
  </a>
  &nbsp;&nbsp;&nbsp;&nbsp;
  <a href="https://instagram.com/yashhpalsingh_sarangdevot" target="_blank">
    <img src="./app/src/main/res/drawable/instagram_logo.png" width="26" align="center" alt="Instagram" /> <strong>Instagram</strong>
  </a>
</p>

**Crafted with ❤️ by Yashpal Singh Sarangdevot**

---

> **Disclaimer:** This software is provided for educational and personal archival purposes. Users are responsible for complying with the Terms of Service of the platforms they interact with.
