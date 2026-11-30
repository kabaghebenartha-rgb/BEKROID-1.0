# Bekroid Android

Bekroid is an Android desktop-style app project. It runs as an app on Android; it does not replace Android or act as a bootable operating system.

## Included in this starter
- Desktop-style home screen
- Bek Files: Android document picker
- Bek Notes: locally saved notes
- Calculator with divide-by-zero protection
- Light/dark appearance preference
- Device information and About screen

## Build an APK with GitHub Actions
1. Open the **Actions** tab in this repository.
2. Select **Build Bekroid Android APK**.
3. If GitHub asks, enable Actions for the repository.
4. Pushes to `main` also trigger a build.
5. Open a completed workflow run and download the `bekroid-android-debug-apk` artifact.

The artifact is a debug APK for testing. It is not a Play Store release.

## Build locally
Requires JDK 17 and Android SDK platform 35. Run:
```bash
gradle assembleDebug
```
The APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Current limitations
Bek Files uses Android's document picker; it is not a full system file manager. The app does not replace Android, install Windows programs, or provide a bootable PC OS.
