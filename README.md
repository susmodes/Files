# Files lite Ultimate++

A native Android application starter built with Kotlin.

## Beta 1.0 currently includes
- Native Android app (not a website or WebView wrapper).
- Android 5.0+ baseline (minSdk 21).
- Folder selection through Android's Storage Access Framework.
- Persisted access to the folder explicitly selected by the user.
- Startup toast: "beta 1.0 by rezz".
- GitHub Actions workflow to build a debug APK and upload it as an Actions artifact.

## Build
GitHub Actions uses JDK 17 and Gradle 8.9, then runs `gradle assembleDebug`.

## Not implemented yet
Directory listing, file editing/deletion, hidden-file browsing, Shizuku/root integration, AxManager integration, and Settings Database editing are not implemented in this starter. Android restricts unrestricted access to `/`; normal access must use Android's supported APIs and user-granted permissions.

The app does not request root, Device Admin, or elevated access.
