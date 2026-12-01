# Bekroid quality audit — 2026-12-01

## Purpose

This audit records what has actually been built, what has been checked, and what must pass before a feature is described as working. It is not a claim that every feature is complete.

## Current verified snapshot

- Development branch: `bekroid/download-engine-fix`
- Audited commit: `fb88a3a6ee94d1d3a0253006590622137dd9e9fa`
- Android build workflow: successful for the audited commit.
- Android artifact: `bekroid-android-debug-apk`, downloaded and checked as a ZIP containing `app-debug.apk` (6,051,964 bytes).
- APK SHA-256: `b2f040312df8501df9317eb72cad44ac114cffe7c60f3402c915d40d0369674b7e`
- PC OS workflow: configured to build an x86_64 Buildroot ISO and run a QEMU serial-console boot smoke test; the run was still in progress at audit time. No bootable-image success is claimed until that workflow completes successfully and its log/artifact is inspected.
- Physical-device testing: not performed by cloud CI; installation and real use on the itel A6611L remain unverified.

## Goal-by-goal status

### 1. Downloads and app access

Implemented in the Android app:
- Direct HTTP/HTTPS download requests use Android DownloadManager.
- Browser download links are handed to Android DownloadManager.
- Downloads window reads system download records and offers open/remove actions.
- Official app entries hand off to Google Play or the official app/site when available.
- Bek Files uses Android's Storage Access Framework and user-granted folder permissions.

Limits that must remain clear:
- This is not an unrestricted downloader. It does not extract protected streaming media or bypass platform restrictions.
- YouTube offline viewing must use YouTube's official feature where available.
- Bek Store is a curated Google Play launcher, not an independent app marketplace.
- Bek Browser uses Android WebView; it is not the full Chrome application.
- File access is limited to folders the user grants through Android's document provider.

Required tests:
- Download a small known public HTTPS file; verify completion, notification, open, and remove.
- Test invalid URLs, non-HTTP schemes, redirects, interrupted connectivity, and duplicate filenames.
- Test Downloads and file picker on Android 10 and a newer Android version.
- Test folder create/rename/delete only inside a user-granted test folder.

### 2. Bekroid PC OS

Implemented/configured:
- Buildroot x86_64 QEMU configuration.
- GRUB2 ISO generation configuration.
- Bekroid system identity files and startup messaging.
- CI QEMU serial-console boot smoke test.

Not yet verified:
- The latest PC OS workflow has not yet completed successfully in the audited snapshot.
- A graphical desktop, full networking UI, app suite, installer, and daily-use OS are not complete.

Required tests:
- Build the ISO reproducibly.
- Confirm QEMU reaches the expected init/login prompt in serial logs.
- Inspect the ISO contents and artifact checksum.
- Add a graphical desktop only after the minimal boot milestone is stable.
- Never write this x86_64 image to Android system partitions.

### 3. PC-style design integration

Implemented in Android:
- Desktop-style home screen, app shortcuts, Start panel, taskbar, movable/resizable app windows, minimize/restore, dark/light setting, and internal app screens.

Still required:
- UI screenshot review at small and large screen sizes.
- Test window movement, maximize/restore, minimize/restore, scrolling, and orientation changes.
- Improve accessibility labels, touch target consistency, and low-memory behaviour.
- Reuse shared visual tokens across Android and PC OS rather than assuming one binary can run on both.

### 4. Bek VM inside the Android APK

Current Android code is a VM profile/readiness screen only. It does not contain a QEMU engine, native VM libraries, virtual disk engine, guest process, display/input bridge, or boot implementation. Selecting an ISO only saves a document URI.

Research decision:
- QubeVM is a QEMU-based Android project with GPL-3.0 licensing. Its upstream project states Android 11+, 64-bit host support, 2 GB RAM minimum, and software TCG by default when KVM is unavailable.
- Bekroid currently has minSdk 23 to preserve older Android support. Android 10 is API 29; Android 11 is API 30. Raising the whole app to API 30 would exclude Android 10.
- The target itel A6611L has been reported as a 2 GB RAM device. This is at the published minimum, not comfortable headroom for a guest plus Android and Bekroid.
- QubeVM is therefore a research candidate, not an approved drop-in dependency. Its ABI outputs, exact minimum SDK, dependencies, license notices/source obligations, native build reproducibility, and device behaviour must be independently checked before integration.
- Android NDK libraries must be packaged for the matching device ABI under the APK's `lib/<abi>/` paths. A successful Kotlin/Gradle build alone does not prove native VM support.

Decision:
- Keep the VM start action disabled until a real engine is built and a guest boot test passes.
- Do not raise Bekroid's base minSdk just to force an engine into the app.
- First build and test a tiny Linux guest on a supported Android 11+ ARM64 device, then consider an optional engine module or a separately gated compatible build.
- If the itel A6611L is Android 10/API 29, do not promise it can run the VM. Bekroid Android itself should remain installable there if its existing minSdk 23 build passes.

## Release gates

A feature can only be labelled:

1. **Implemented** — code exists.
2. **Build-verified** — CI build passes for the exact commit.
3. **Automated-test verified** — relevant tests pass.
4. **Emulator-verified** — behaviour passes in an Android emulator or QEMU guest.
5. **Device-verified** — behaviour passes on named physical hardware and OS version.

Do not promote a feature to a higher gate without evidence. In particular, an APK build does not prove device compatibility, and an ISO file does not prove successful boot.

## Reference material

- Buildroot manual: https://www.buildroot.org/downloads/manual/manual.html
- Buildroot QEMU boot and runtime testing guidance: https://nightly.buildroot.org/manual.html
- Android DownloadManager API: https://developer.android.com/reference/android/app/DownloadManager
- Android API levels: https://developer.android.com/guide/topics/manifest/uses-sdk-element
- Android NDK ABI packaging: https://developer.android.com/ndk/guides/abis
- Android native-code integration: https://developer.android.com/studio/projects/add-native-code
- QubeVM upstream project and requirements: https://github.com/rhn-1k/QubeVM
- QubeVM releases: https://github.com/rhn-1k/QubeVM/releases

## Final audit conclusion

The Android project currently has a successful debug build and a retrievable APK artifact. Its desktop shell, basic downloads, app handoff, and user-granted file management are implemented but still need physical-device tests. The PC OS build/boot test is pending. The Android VM engine is not implemented. These boundaries are intentional and must remain visible until each release gate is passed.
