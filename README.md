# BEKROID — Unified Project

Bekroid is one project with three connected environments. They share a visual identity and application ecosystem, but each environment uses the runtime technology required by its host.

## The three environments

### 1. Bekroid Android
A desktop-style Android application that runs on top of Android. It provides a Bekroid desktop, taskbar, Start menu, internal app windows, a WebView browser, notes, calculator, downloads list, settings, folder management and an App Library for launchable Android apps. Most third-party Android apps still open as separate Android activities rather than being embedded in Bekroid windows.

- Source: `app/`
- Android 10+ standard edition: `standard` product flavor.
- It does not replace Android or boot the phone.

### 2. Bekroid PC OS
A separate Linux-based operating-system project.

- Source and configuration: `pc-os/`
- x86_64 target: minimal Buildroot ISO for conventional PC virtual machines.
- ARM64 target: kernel plus initramfs bundle for ARM64 guest experiments.
- Both require passing QEMU boot smoke tests before being described as bootable releases.
- It is not Android phone firmware.

### 3. Bek VM
Bek VM is the virtual-machine component intended to run guest operating systems inside Bekroid Android.

- Source, integration and notices: `vm/`.
- Engine candidate: QubeVM/QEMU, pinned to upstream commit `7723b0feaab3b24a62b0c2da6959ce02adbd8f86` (QubeVM 7.1.6).
- The optional `vm` Android product flavor has minSdk 30 (Android 11+); the standard flavor remains minSdk 29 (Android 10+).
- The VM activity is registered inside the Bekroid VM edition. It uses the QubeVM VM manager and native ARM64-host QEMU libraries, rather than launching the standalone QubeVM app.
- The build preparation script downloads the official ARM64-host release package and verifies its SHA-256 before extracting native libraries.
- Bekroid removes QubeVM's broad `MANAGE_EXTERNAL_STORAGE` permission from the VM edition's merged manifest. VM images should use Android's document picker and private app storage.
- The first guest architecture for the Android tablet is AArch64/ARM64. x86_64 guests require cross-architecture emulation on ARM64 and may be slow.
- A successful APK build still does not prove that a guest boots on a physical device. The engine edition remains experimental until a real guest boot, clean shutdown, display, input and storage tests pass.

## Four main development goals

1. **Downloads and app access:** supported direct-file downloads, a clear downloads manager, official app-store handoff and transparent install confirmation.
2. **Bekroid PC OS:** a small bootable Linux guest first, followed by a lightweight graphical desktop and core apps.
3. **PC-style design:** desktop, windows, taskbar, app library, files, settings and consistent visual identity.
4. **Bek VM inside Bekroid Android:** native QEMU engine, isolated virtual disks, display/input, safe networking and tested PC OS boot.

These goals are developed in stages. Build success is not the same as successful device testing or a working guest OS.

## Build workflows

Open the GitHub **Actions** page and select the latest successful workflow run.

- **Bekroid Android editions:** uploads `bekroid-android-standard-debug-apk` and, if its build succeeds, `bekroid-android-vm-experimental-debug-apk`.
- **Bekroid PC OS preview:** uploads the x86_64 QEMU preview and ARM64 guest bundle after their separate boot tests succeed.

Debug APKs are test builds, not production releases. Keep the Android 10+ standard edition separate from the larger Android 11+ VM edition.

## Compatibility and safety

- Bekroid Android standard edition supports Android 10 (API 29) and newer.
- The QubeVM library requires Android 11 (API 30) or newer and is included only in the optional VM flavor.
- On stock Android without accessible KVM, QEMU relies on software emulation. Performance depends on the guest architecture and device CPU.
- Never expose Android system partitions or physical device disks to a guest.
- Do not write a PC OS image to a phone partition.
- Bek Files and VM image selection use Android's document-provider permissions; the app does not claim unrestricted access to the phone's files.
- Bek Browser downloads supported ordinary HTTP/HTTPS links. Protected streaming media and platform-restricted downloads must use official provider features.
- QubeVM is GPL-3.0. See `vm/THIRD_PARTY_NOTICES.md`; corresponding source and license notices must accompany any redistribution of the VM edition.
