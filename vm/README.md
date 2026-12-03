# Bek VM — Architecture and Development Status

Bek VM is the virtual-machine component of Bekroid. It runs guest operating systems inside the Bekroid Android VM edition.

## Current integration

The development branch contains one experimental **Android 11+ ARM64 VM-enabled APK**.

- QubeVM source is pinned to commit `7723b0feaab3b24a62b0c2da6959ce02adbd8f86` (release 7.1.6).
- The preparation script downloads the matching ARM64-host release package and verifies its SHA-256 before extracting native libraries.
- The QubeVM Android library is compiled into the APK when the build uses `-PwithQubeVm=true`.
- Bekroid's `BekVmActivity` subclasses the QubeVM VM manager activity and selects the AArch64 guest architecture.
- The VM build has minSdk 30 (Android 11+).
- The APK includes ARM64-host QEMU libraries, including the AArch64 and x86_64 guest emulators, plus QubeVM support libraries.
- Bekroid opens the in-app VM manager; it does not launch a second standalone emulator app.

The Android CI workflow has successfully prepared the pinned source, built the VM APK, verified its signature and alignment, checked its package metadata, and uploaded the artifact. This proves build/package success only. It does not prove a guest boots on a physical tablet.

## Bekroid Android process and storage boundary

The integration preparation script patches the pinned QubeVM manifest so its VM manager screens and VM service run in the dedicated Android process `:bekvm`. Bekroid's main desktop remains in the default process. This is required because the pinned QubeVM service calls `System.exit(0)` after a guest exits to unload native QEMU libraries; without process isolation that call would terminate the desktop as well.

The VM foreground service is declared as Android's `specialUse` type, with `FOREGROUND_SERVICE_SPECIAL_USE` and the required subtype property. A user-started VM session is not a data-transfer task, so the upstream `dataSync` declaration is not reused. Google Play distribution still requires the appropriate foreground-service declaration and policy review.

QubeVM's legacy all-files-access prompt is skipped for the Bekroid package. Guest files stay in app-private storage; user-selected files continue to use Android's document picker. CI inspects the merged APK manifest for these requirements.

These are source/build integration changes, not proof that the VM can boot on a physical device.

## First device and guest target

The intended first test device is the Pad Q17 Air (Android 14, ARM64, 8 GB RAM, MTK6750V / Cortex-A53 CPU).

- Begin with a small ARM64 Linux guest, not Windows or a large x86_64 desktop.
- Start with one virtual CPU and around 512 MB guest RAM, then adjust using actual device measurements.
- Check KVM availability at runtime. If `/dev/kvm` is unavailable, QEMU uses software translation and may be slow.
- An x86_64 guest on the ARM64 host requires cross-architecture emulation and is not the first performance target.

## Storage and safety

- Keep guest disks in Bekroid's app-private storage by default.
- Select boot media through Android's document picker.
- The VM flavor removes QubeVM's broad `MANAGE_EXTERNAL_STORAGE` request.
- Do not expose host physical disks, Android system partitions or arbitrary host paths to a guest.
- Validate image size and free storage before copying or running images.
- Test clean shutdown, force-stop handling and orphan-process cleanup before public release.
- Do not enable bridged networking or external QMP access by default.

## Licensing

QubeVM is GPL-3.0. The upstream source revision, release package checksum and license notes are documented in `THIRD_PARTY_NOTICES.md`. Preserve the license and provide the required corresponding source and notices when redistributing the VM edition.

## Remaining verification

1. Install the VM APK on the Android 14 ARM64 tablet.
2. Confirm the QEMU native libraries load without crashing.
3. Create a small ARM64 guest and boot a known-good Linux initramfs.
4. Verify display, touch/keyboard input, clean shutdown and persistent private virtual-disk storage.
5. Test resume/rotation, low-memory handling, thermal behaviour and app lifecycle.
6. Verify guest networking only after local boot and storage tests pass.

Until these tests pass, Bek VM is an integrated experimental engine, not a device-verified virtual computer. Do not claim Bekroid PC OS already boots inside the app.
