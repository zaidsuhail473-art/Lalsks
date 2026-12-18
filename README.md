# Lumen Launcher (Android)

Minimalist, battery-friendly Android home screen launcher written in Kotlin with standard AndroidX & Material 3 components.

## Build APK (GitHub Actions / ZipToApk / Android Studio)

- **Minimum SDK**: Android 8.0 (API 26)
- **Target / Compile SDK**: Android 14 (API 34)
- **Gradle / AGP**: Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24

### Option 1: ZipToApk
1. Download the project ZIP from the studio or zip the contents of this `android/` folder.
2. Upload the `.zip` directly to ZipToApk to compile a signed/debug APK.

### Option 2: GitHub Actions
1. Push the contents of `android/` to a GitHub repository.
2. The included `.github/workflows/build-apk.yml` workflow automatically runs `gradle assembleDebug` and uploads `LumenLauncher-debug-apk`.

### Option 3: Local Gradle
```bash
gradle assembleDebug
```
