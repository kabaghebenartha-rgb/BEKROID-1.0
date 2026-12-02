# BEKROID — Unified Project

Bekroid is one project with three connected environments. They share a visual identity and application ecosystem, but each environment uses the system technology required by its host.

## The three environments

### 1. Bekroid Android
A desktop-style Android application (APK) that runs on top of Android. It provides a Bekroid desktop, taskbar, Start menu, internal app windows, a WebView browser, notes, calculator, downloads list, settings, a Storage Access Framework folder browser with create-folder and long-press rename/delete actions, and an App Library that discovers launchable Android apps without requesting broad package-list access. Third-party Android apps still open as separate Android activities rather than being embedded in Bekroid windows.

- Source: `app/`
- Build: GitHub Actions workflow **Build Bekroid Android APK**
- It does not replace Android or boot the phone.

### 2. Bekroid PC OS
A separate Linux-based operating system for compatible x86_64 computers and virtual machines.

- Source and configuration: `pc-os/`
- Build: GitHub Actions workflow **Build Bekroid PC OS preview**
- Initial target: a minimal QEMU x86_64 preview image built with Buildroot.
- It is not an Android phone firmware.

### 3. Bek VM
The virtual-machine environment intended to manage guest operating systems and boot Bekroid PC OS images from inside Bekroid Android where device capability permits.

- Architecture, engine evaluation and integration gates: `vm/` (see `vm/ENGINE_EVALUATION.md`).
- Android includes a Bek VM profile screen for saving a machine name, CPU/RAM choices and a selected boot-image reference, plus host Android-version, 64-bit ABI and RAM checks.
- The Android VM engine is not bundled or operational; the profile screen does not boot an ISO. Host readiness checks are informational and do not mean the device is supported. The panel distinguishes the Android 10+ app requirement from the current candidate engine's Android 11+ requirement, and reports ABI, CPU, RAM and /dev/kvm accessibility.
- The PC OS CI builds an x86_64 ISO using GRUB2 and smoke-tests direct kernel/initramfs startup plus full ISO startup through GRUB in QEMU. A separate ARM64 job builds a Linux Image/initramfs guest bundle and smoke-tests it with QEMU for ARM64. Both targets require passing CI runs before their boot paths can be called verified.

## Four main development goals

1. **Downloads and app access:** reliable direct-file downloads, a clear downloads manager, official app-store handoff, and a consistent contextual Download button wherever Bekroid displays a downloadable item or direct file link—without silent installs or bypassing platform restrictions.
2. **Bekroid PC OS:** a branded, bootable x86_64 Linux preview, then a lightweight graphical desktop and core system apps.
3. **PC-style design integration:** a consistent desktop, windows, taskbar, app library, files, settings, and visual identity across Bekroid environments.
4. **Bek VM inside Bekroid Android:** a real isolated virtual-machine engine, virtual disks, display/input, networking and a tested boot path for Bekroid PC OS. The current VM screen is only a profile manager.

These goals are being built in stages. Build success is not the same as successful device testing or a working VM.

## Shared project

- `shared/` — future shared icons, colours, typography and design tokens.
- `apps/` — future cross-environment app specifications and shared app logic.
- `documentation/` — architecture, security, compatibility and release notes.

The Android, PC and VM components cannot all use one identical binary: Android APKs, bootable PC images and virtual-machine engines have different runtime and hardware requirements. They are maintained as one product and repository.

## Build status and downloads

- Android debug APK: open **Actions**, choose a successful **Build Bekroid Android APK** run, and download its `bekroid-android-debug-apk` artifact.
- PC OS preview: open **Actions**, choose a successful **Build Bekroid PC OS preview** run, and download its `bekroid-pc-os-qemu-preview` artifact.
- Artifacts are test builds, not production releases. Check each run's status before installing or testing.

## Android compatibility

Bekroid Android supports Android 10 (API 29) and newer. The app module minimum SDK is API 29; the target SDK remains separately configured for current Android platform behaviour. Features that need Android 11/API 30 or newer must be capability-gated so they do not prevent the base app from installing or working on Android 10. The current QubeVM candidate declares API 30 as its minimum and therefore cannot be added as a required dependency of the Android 10 base app. VM integration must use a separately isolated compatible backend or an optional Android 11+ companion/edition, while the main Bekroid desktop, downloads and files features remain available on Android 10+.

## Safety and compatibility

- Never write a PC OS image to an Android phone partition.
- Test PC OS images in a virtual machine before considering real hardware.
- VM performance on Android depends on CPU architecture, available memory, Android version and whether a suitable acceleration backend is available.
- Bek Files browses a user-granted folder through Android's document provider. It does not have unrestricted access to all phone storage.
- Bek Browser is Android WebView, not full Chrome. It downloads regular HTTP/HTTPS links supported by Android DownloadManager; streaming sites and protected media need their official apps.
- The current download flow asks for confirmation before queuing a supported direct-file download, shows transfer status/progress in Bek Downloads, refreshes active progress while the Downloads window is open, and offers Open/Install APK for completed files. Removing a download also asks for confirmation; Android DownloadManager may delete the associated downloaded file.
- Download actions should appear beside eligible downloadable content across Bek Browser, Bek Store listings where a legitimate direct file is offered, file/resource pages, and future content apps. Each action must identify the file, show size/source when available, report progress and outcome, and route the completed file into Bek Downloads. Do not show a misleading Download button for content that cannot legally or technically be downloaded.
- Bek Store is a curated launcher for official Google Play listings, not an independent app marketplace. YouTube videos must use YouTube's own offline feature where available; Bekroid does not extract videos into MP4 files.
- Do not assume Windows desktop programs run on Bekroid Android or Bekroid PC OS. Compatibility needs a suitable runtime and testing.

## Optional Firebase integration

Firebase is a cloud service used by the Android app through SDK libraries; it is not an APK that must be installed on the tablet.

Current status:
- Firebase is not connected to the Android app yet.
- The Android Gradle project currently has no Firebase SDK or Google Services Gradle plugin configured.
- No Firebase project configuration file is present in the repository.
- Bekroid continues to work without Firebase.

Safe integration sequence:
1. Create a Firebase project for Bekroid in the Firebase Console using an account authorised by the project owner.
2. Register the Android app using the exact application ID: `com.bekroid.android`.
3. Download the generated `google-services.json` configuration file and place it in the Android app module at `app/google-services.json`.
4. Add only the Firebase SDK features that Bekroid actually needs, starting with Authentication or Firestore only if there is a clear feature requirement.
5. Configure strict database and storage security rules before enabling cloud data.
6. Test on a development build and keep Firebase optional until sign-in, offline behaviour, error handling and security rules are verified.

Do not commit private service-account keys, admin SDK credentials, or other server secrets. Do not enable paid billing or public database access just to make the first connection work. A Firebase configuration file is project-specific and must come from the owner's Firebase Console; it must never be invented.

## Development principles

1. Keep builds reproducible and pin toolchain versions.
2. Run automated builds and inspect their logs before calling a build successful.
3. Separate build success from emulator boot tests and physical-device tests.
4. Do not claim a feature works until it has been tested.
5. Prioritize a polished, responsive desktop experience without sacrificing stability or device safety.
