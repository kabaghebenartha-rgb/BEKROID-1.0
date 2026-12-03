# Bek VM Android engine evaluation

Updated: 2026-12-03

## Decision

QubeVM is the selected engine for the experimental Android 11+ VM edition. It is a QEMU-based Android project with an ARM64 host build and a Java/JNI manager.

Upstream:
- Project: https://github.com/rhn-1k/QubeVM
- Release: 7.1.6 (28 November 2026)
- Pinned source commit: `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`
- QEMU version: 11.1.3
- Official ARM64-host APK: `qube-q11.1.3-android-arm64-v8a-release.apk`
- Verified SHA-256: `37c633b161182e7c600f8401f74429ef6914abb6bef293ab67fb9d72916cb727`
- License: GPL-3.0

## Android compatibility

The VM-enabled APK targets Android 11/API 30 or newer because the pinned QubeVM library requires minSdk 30. It is built as the `vm` product flavor. The current development branch does not build a second Android 10 flavor; the VM-enabled edition must not be advertised as supporting Android 10.

The APK's QEMU native host libraries are currently packaged for `arm64-v8a`. This is a single APK for supported ARM64 devices, not a multi-ABI universal binary.

## Integration implementation

The development branch:
1. Clones QubeVM at the pinned source revision.
2. Downloads the matching official ARM64-host release package and verifies its SHA-256.
3. Extracts the ARM64-host QEMU native libraries and QEMU version asset.
4. Copies the QubeVM Android library into a generated vendor directory for the VM build.
5. Aligns the cloned library's compile/target SDK to Bekroid's API 35 build toolchain while retaining minSdk 30.
6. Renames QubeVM's internal `AppTheme` resources to `QubeAppTheme` to avoid resource collisions.
7. Adds Bekroid's `BekVmActivity`, selecting AArch64 as the first guest architecture and loading the corresponding QEMU native library.
8. Removes QubeVM's broad `MANAGE_EXTERNAL_STORAGE` request from the merged VM app manifest.
9. Preserves GPL-3.0 license text and pinned source revision details in the third-party notices.

The QubeVM manager includes its own machine settings, service, JNI executor, display activity, touch/keyboard input and QEMU integration. It is compiled into the Bekroid VM APK rather than launched as a separate installed app.

## Device compatibility

First device target: Pad Q17 Air, Android 14, arm64-v8a, 8 GB RAM, MediaTek MTK6750V with Cortex-A53 cores.

The Android version and host ABI meet the stated baseline. This does not prove KVM access, usable performance or successful boot. The VM activity checks whether `/dev/kvm` is accessible. Otherwise QEMU uses software emulation.

First guest target: AArch64/ARM64 Linux with a small initramfs. An x86_64 guest on this ARM64 CPU needs cross-architecture emulation and may be slow. Start with one vCPU and around 512 MB RAM, then measure memory use, temperature and responsiveness.

## Build and test gates

- [x] Pinned QubeVM source and release package checksum.
- [x] VM APK compiled in CI.
- [x] APK signature, alignment and package metadata checks passed.
- [x] ARM64 QEMU native libraries present in the generated APK.
- [ ] Install on the Android 14 tablet.
- [ ] Confirm QEMU libraries load on the physical device.
- [ ] Boot a known-good ARM64 Linux guest.
- [ ] Verify display/input, clean shutdown and persistent private virtual-disk storage.
- [ ] Test app resume/rotation, low-memory handling and thermal behaviour.
- [ ] Verify guest networking after basic boot and storage tests.

A successful APK build is not a guest boot test. Keep the VM edition labelled experimental until the physical-device gates pass.

## License and redistribution

QubeVM is GPL-3.0. Preserve the license, include the pinned source and any Bekroid integration modifications in the corresponding-source distribution, and provide required notices with the VM edition. See `THIRD_PARTY_NOTICES.md`.
