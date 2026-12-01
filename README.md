# BEKROID — Unified Project

Bekroid is one project with three connected environments. They share a visual identity and application ecosystem, but each environment uses the system technology required by its host.

## The three environments

### 1. Bekroid Android
A desktop-style Android application (APK) that runs on top of Android. It provides a Bekroid desktop, taskbar, Start menu, internal app windows, browser, notes, calculator, downloads entry point, settings, and Android document access.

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
- Android includes a Bek VM profile screen for saving a machine name, CPU/RAM choices and a selected boot-image reference.
- The Android VM engine is not yet bundled or operational; the profile screen does not boot an ISO.
- The PC OS CI now configures a bootable x86_64 ISO using GRUB2 and runs a serial-console QEMU boot smoke test before publishing its preview artifact.

## Shared project

- `shared/` — future shared icons, colours, typography and design tokens.
- `apps/` — future cross-environment app specifications and shared app logic.
- `documentation/` — architecture, security, compatibility and release notes.

The Android, PC and VM components cannot all use one identical binary: Android APKs, bootable PC images and virtual-machine engines have different runtime and hardware requirements. They are maintained as one product and repository.

## Build status and downloads

- Android debug APK: open **Actions**, choose a successful **Build Bekroid Android APK** run, and download its `bekroid-android-debug-apk` artifact.
- PC OS preview: open **Actions**, choose a successful **Build Bekroid PC OS preview** run, and download its `bekroid-pc-os-qemu-preview` artifact.
- Artifacts are test builds, not production releases. Check each run's status before installing or testing.

## Safety and compatibility

- Never write a PC OS image to an Android phone partition.
- Test PC OS images in a virtual machine before considering real hardware.
- VM performance on Android depends on CPU architecture, available memory, Android version and whether a suitable acceleration backend is available.
- A WebView browser is not a complete Chrome replacement. Some sites, logins, protected media and downloads may require the official Android app or system browser.
- Do not assume Windows desktop programs run on Bekroid Android or Bekroid PC OS. Compatibility needs a suitable runtime and testing.

## Development principles

1. Keep builds reproducible and pin toolchain versions.
2. Run automated builds and inspect their logs before calling a build successful.
3. Separate build success from emulator boot tests and physical-device tests.
4. Do not claim a feature works until it has been tested.
5. Prioritize a polished, responsive desktop experience without sacrificing stability or device safety.
