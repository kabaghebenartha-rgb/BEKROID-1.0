# Bek VM — Architecture and Development Status

Bek VM is the virtual-machine component of the unified Bekroid project. Its purpose is to create and manage guest computers and run a compatible guest operating system inside Bekroid Android.

## Current integration

The development branch now contains an **experimental Android 11+ VM edition** based on QubeVM/QEMU.

- QubeVM source is pinned to commit `7723b0feaab3b24a62b0c2da6959ce02adbd8f86` (release 7.1.6).
- The preparation script downloads the matching ARM64-host QubeVM release package and verifies its SHA-256 before extracting the native libraries.
- The QubeVM Android library is compiled as a dependency only when the Gradle property `withQubeVm=true` is supplied.
- A Bekroid activity subclasses QubeVM's VM manager activity and selects the AArch64 guest architecture for the first tablet test.
- The VM product flavor requires Android 11/API 30. The standard Bekroid app remains Android 10/API 29 compatible.
- The VM activity uses QubeVM's machine manager, QEMU service and QGE display path. It is not a link to a separate emulator app.

The Android build workflow has two jobs: a standard edition and an experimental VM edition. A workflow success will prove the APKs compile and package. It will not prove the VM boots on the user's physical tablet.

## First device and guest target

The first device for testing is the Pad Q17 Air (Android 14, ARM64, 8 GB RAM, MTK6750V / Cortex-A53 CPU).

- Start with a small ARM64 Linux guest, not Windows or a large x86_64 desktop.
- Use conservative guest resources: begin with one virtual CPU and around 512 MB RAM, then adjust from device measurements.
- Check KVM availability at runtime. If `/dev/kvm` is unavailable, QEMU uses software translation and may be slow.
- The PC OS CI is being prepared to build an ARM64 Linux kernel/initramfs guest bundle. Boot that guest in QEMU before trying the larger x86_64 ISO.
- The x86_64 ISO is intended for conventional PC virtual machines. Running it on the ARM tablet requires cross-architecture emulation and is not the first performance target.

## Android compatibility

- Standard Bekroid: Android 10+ (minSdk 29).
- VM edition: Android 11+ (minSdk 30).
- Android 10 devices must not be forced to install the VM flavor.
- The QubeVM source uses an Application class, service, settings screens, native JNI bridge and display activities. The integration keeps those components in the optional VM flavor and does not replace the standard edition.

## Storage and safety

- Keep guest disks in Bekroid's app-private storage by default.
- Select guest boot media through Android's document picker.
- Do not grant all-files storage access by default; the VM flavor removes QubeVM's `MANAGE_EXTERNAL_STORAGE` request.
- Do not expose host physical disks, Android system partitions or arbitrary host paths to a guest.
- Validate image size and free storage before copying or running images.
- Provide clean shutdown and force-stop handling before public release.
- Do not enable bridged networking or external QMP access by default.

## Licensing

QubeVM is GPL-3.0. The upstream source revision, release package checksum and license notes are documented in `THIRD_PARTY_NOTICES.md`. Before distributing the VM edition, include the required corresponding source and notices. The standard APK does not include the QubeVM library.

## Status

**Implemented in the development branch:** optional VM product flavor, pinned QubeVM source preparation, ARM64 native library extraction with checksum verification, app manifest integration, QubeVM manager activity and desktop entry-point connection.

**Awaiting verification:** Android VM flavor compilation after manifest/theme integration, installation on the Pad Q17 Air, QEMU library loading, first ARM64 guest boot, display/input, clean shutdown, and persistent private virtual-disk behaviour.

A successful compile alone is not a boot test. Keep the feature labelled experimental until those physical-device tests pass.
