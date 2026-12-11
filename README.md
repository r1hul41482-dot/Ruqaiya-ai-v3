# Ruqaiya Pro V23 — Native Android Kotlin + Jetpack Compose Project

- **App Name:** Ruqaiya Pro
- **Package:** `com.devil.ruqaiya`
- **Version:** `5.0` (`versionCode = 50`)
- **SDK:** `minSdk = 24`, `targetSdk = 34`, `compileSdk = 34`
- **UI:** 100% Native Jetpack Compose + Material 3 (NO WebView wrapper)

## Build `app-debug.apk`
### Option 1: Android Studio
1. Open this folder directly in **Android Studio**.
2. Wait for Gradle 8.7 sync to complete.
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)** (or run `gradle assembleDebug` in terminal).
4. Find APK at `app/build/outputs/apk/debug/app-debug.apk`.

### Option 2: GitHub Actions (No PC Android Studio needed)
1. Upload this folder to a GitHub repository.
2. Open the **Actions** tab and run **Build Ruqaiya Pro Debug APK** (`.github/workflows/build-apk.yml`).
3. Download the compiled `Ruqaiya-Pro-V23-Debug-APK` artifact.
