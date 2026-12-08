# Files lite Ultimate++

**Stable release: 1.4**

Native Android file manager built with Kotlin.

## Features
- Browse files using the app's available storage access mode.
- Text editor for supported text files.
- Copy and move files and folders.
- Search files and folders.
- Delete files and folders with confirmation.
- Shizuku and root backends where configured and authorized.
- Storage Access Framework mode for user-granted access.

## Compatibility
- Minimum Android version: Android 7.0 (API 24).
- Built with JDK 17 and Android Gradle tooling.
- Application ID: `com.rezz.fileslite`.

## Build
GitHub Actions builds the Android APK. Open the Actions page and download the artifact from the latest successful workflow run.

## Safety
Privileged file operations can modify or remove data. Review paths carefully and test with disposable files before using them on important data. Root and Shizuku access are optional and require separate authorization.

## Version
- Version name: `1.4`
- Version code: `6`
