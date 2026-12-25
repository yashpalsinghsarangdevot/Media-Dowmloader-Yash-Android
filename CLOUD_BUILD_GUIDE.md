# ☁️ Cloud Build Setup for Media Downloader Android

## What Was Added

Two GitHub Actions workflows were created in `.github/workflows/`:

| File | Purpose | Trigger |
|------|---------|---------|
| `android-build.yml` | Builds Debug & Release APKs | Push to main/master, PR, or manual |
| `android-release.yml` | Builds Signed APK + AAB + GitHub Release | Push a version tag (e.g., `v1.0.1`) |

---

## 🚀 How to Use

### Step 1: Push to GitHub
```bash
cd "C:\Users\yashp\Documents\Projects\Media Downloader android v1.0"
git add .
git commit -m "Add cloud build workflows"
git push origin main
```

### Step 2: Watch the Build
1. Go to your GitHub repo → **Actions** tab
2. You'll see "Android Build (Cloud)" running
3. Wait ~5-10 minutes for completion

### Step 3: Download the APK
1. Click the completed workflow run
2. Scroll down to **Artifacts**
3. Download `debug-apk` or `release-apk`

---

## 🔑 For Signed Release Builds (Optional)

To build **signed** APKs for Play Store distribution:

### 1. Generate a Keystore (if you don't have one)
```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

### 2. Add GitHub Secrets
Go to your repo → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**

| Secret Name | Value |
|-------------|-------|
| `KEYSTORE_BASE64` | Base64-encoded keystore file (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Your keystore password |
| `KEY_PASSWORD` | Your key password |

### 3. Create a Release
```bash
git tag v1.0.0
git push origin v1.0.0
```
This triggers the signed release workflow, which:
- Builds signed APK + AAB
- Creates a GitHub Release with the APK attached
- Uploads artifacts for download

---

## 📱 What Your Users Get

| Build Type | File | Use Case |
|------------|------|----------|
| Debug APK | `app-debug.apk` | Testing, development |
| Release APK (unsigned) | `app-release-unsigned.apk` | Sideloading (requires "Install from unknown sources") |
| Release APK (signed) | `app-release.apk` | Distribution, Play Store |
| Release AAB | `app-release.aab` | Google Play Store upload |

---

## ⚠️ Important Notes

1. **No code changes needed** — Your existing Gradle project works as-is
2. **Free tier** — GitHub Actions gives 2000 free minutes/month for private repos, unlimited for public
3. **yt-dlp auto-update** — The Android app already calls `updateYoutubeDL()` on startup, so yt-dlp stays current automatically
4. **Build time** — First build takes ~10 min; subsequent builds with caching take ~3-5 min

---

## 🎯 Summary

- ✅ Push code to GitHub → APK builds automatically in the cloud
- ✅ Download APK from GitHub Actions artifacts
- ✅ No Android Studio or local Gradle needed
- ✅ yt-dlp auto-updates on every app launch (already implemented in `MediaDownloaderApp.kt`)
