# BEKROID — Unified Project

Bekroid is one product with three connected environments. Each uses the runtime technology required by its host.

## 1. Bekroid Android

A desktop-style Android application that runs on top of Android. It provides a Bekroid desktop, taskbar, Start menu, app windows, browser, notes, calculator, downloads, settings, file access and an App Library.

- The current development branch builds one **Android 11+ (API 30+) VM-enabled APK**.
- The APK includes the Bekroid desktop shell and QubeVM/QEMU engine together.
- The native VM engine currently targets **ARM64 Android devices (arm64-v8a)**. It is not a multi-ABI universal build.
- Bekroid does not replace Android, install firmware, or boot the phone.

## 2. Bekroid PC OS

A separate Linux-based operating-system project.

- Source and configuration: `pc-os/`
- x86_64 target: a minimal Buildroot ISO for conventional PC virtual machines.
- ARM64 target: a Linux kernel plus initramfs bundle for ARM64 guest experiments.
- Both need successful QEMU boot tests before they can be called working preview images.
- It is not Android phone firmware.

## 3. Bek VM

Bek VM runs a guest operating system inside the Bekroid Android VM edition.

- Engine: QubeVM/QEMU, pinned to upstream commit `7723b0feaab3b24a62b0c2da6959ce02adbd8f86` (QubeVM 7.1.6).
- The build downloads the matching upstream ARM64-host package and verifies its SHA-256 before extracting native libraries.
- Bekroid launches its in-app VM manager activity; it does not launch the standalone QubeVM app.
- The VM edition requires Android 11/API 30 or newer.
- The first guest target is ARM64 Linux. x86_64 guests on an ARM64 tablet require cross-architecture emulation and may be slow.
- The VM APK build has passed CI packaging and signature/alignment checks. A physical-device guest boot has **not** yet been verified.

## Current build status

- **Android VM APK:** a successful CI artifact exists for the development branch. Install and guest-boot testing on the target Android 14 tablet are still required.
- **PC OS:** Buildroot successfully creates the kernel and root filesystem. The QEMU smoke-test checks are being corrected to recognize the actual BusyBox login prompt. Do not call the ISO ready until the updated workflow passes and its artifacts are inspected.
- **Physical-device testing:** not performed by cloud CI.

## Build workflows

Open the GitHub **Actions** page and select the latest successful run.

- **Build Bekroid Android 11+ Universal APK:** uploads `bekroid-android-11plus-universal-apk`. Despite the workflow's historical name, the native QEMU host libraries in this build are ARM64-only.
- **Build Bekroid PC OS preview:** uploads x86_64 and ARM64 preview artifacts only after their boot tests pass.

Debug APKs and OS images are test builds, not production releases.

## Compatibility and safety

- The VM-enabled APK requires Android 11/API 30+ and an ARM64 host ABI.
- On stock Android without accessible KVM, QEMU uses software emulation. Performance depends on the guest architecture and device CPU.
- Start with a small ARM64 Linux guest and conservative CPU/RAM settings.
- Store VM disks in Bekroid's private app storage by default.
- Use Android's document picker for user-selected images. Never expose Android system partitions or physical host disks to a guest.
- Do not write a PC OS image to a phone partition.
- Bek Browser uses Android WebView; it is not the full Chrome application.
- Downloads support ordinary direct HTTP/HTTPS file links. Protected streaming media and platform-restricted downloads must use official provider features.
- QubeVM is GPL-3.0. See `vm/THIRD_PARTY_NOTICES.md`; required corresponding source and notices must accompany redistribution of the VM edition.
