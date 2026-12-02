# Bek VM Android engine evaluation

Updated: 2026-12-02

## Decision

QubeVM is the selected first integration candidate for the Android 11+ VM edition. It is a QEMU-based Android VM project with an ARM64 host build and a Java/JNI manager, so it is a better fit for the Pad Q17 Air than starting a QEMU Android port from zero.

Upstream:
- Project: https://github.com/rhn-1k/QubeVM
- Release: 7.1.6 (28 November 2026)
- Pinned source commit: `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`
- QEMU version: 11.1.3
- Official ARM64-host APK: `qube-q11.1.3-android-arm64-v8a-release.apk`
- Verified SHA-256: `37c633b161182e7c600f8401f74429ef6914abb6bef293ab67fb9d72916cb727`
- License: GPL-3.0

## Why two Bekroid Android editions

Bekroid standard remains Android 10+ / minSdk 29. The QubeVM Android library sets minSdk 30, so it must not be a mandatory dependency of the standard app. The Gradle build has separate product flavors:
- `standard`: minSdk 29; no QubeVM library.
- `vm`: minSdk 30; applicationId suffix `.vm`; QubeVM library and VM activity included.

This retains Android 10 support while enabling the QubeVM candidate on Android 11+.

## Integration implementation

The development branch now:
1. Clones QubeVM at the pinned source revision.
2. Downloads the matching official ARM64-host release APK and verifies its SHA-256.
3. Extracts the ARM64-host QEMU native libraries and QEMU version asset.
4. Copies the QubeVM Android library into a generated vendor directory for the VM build only.
5. Adjusts the cloned library's compile/target SDK for Bekroid's API 35 build toolchain while retaining minSdk 30.
6. Renames QubeVM's internal `AppTheme` resources to `QubeAppTheme` to avoid collision with Bekroid's own desktop theme.
7. Integrates a Bekroid VM activity subclass and sets AArch64 as the first guest target.
8. Removes QubeVM's broad `MANAGE_EXTERNAL_STORAGE` request from the merged VM app manifest. VM images should use document-picker access and private app storage.
9. Preserves QubeVM's GPL-3.0 license and source revision details in the third-party notices.

The QubeVM manager contains its own machine settings, service, JNI executor, display activity, touch/keyboard input and QEMU integration. It is not a tiny standalone .so; therefore the library source and its resources are included in the VM flavor.

## Device compatibility

First device: Pad Q17 Air, Android 14, arm64-v8a, 8 GB RAM, MediaTek MTK6750V with eight Cortex-A53 cores.

The Android version and host ABI meet the candidate's stated baseline. This does not prove KVM access, usable performance or successful boot. The VM activity checks `/dev/kvm` and enables KVM only when the device node is accessible. Otherwise QEMU uses software emulation.

First guest target should be AArch64/ARM64 Linux with a small initramfs. An x86_64 guest on this ARM64 CPU needs cross-architecture emulation and may be too slow for a good tablet demonstration. Start with one vCPU and around 512 MB guest RAM, then measure free memory, temperature and responsiveness.

## Build and test gates

- Standard APK build must pass independently.
- VM APK build and manifest merge must pass.
- Install the VM edition on the Android 14 tablet.
- Confirm QEMU native libraries load without crashing.
- Create a small ARM64 guest profile and boot a known-good ARM64 initramfs.
- Verify QGE display, touch/keyboard input, clean shutdown and persistent guest disk storage.
- Test app resume/rotation and low-memory handling.
- Verify guest networking only after local boot and storage tests pass.

Until these pass, label the VM build experimental and do not claim that Bekroid PC OS already boots inside the app.

## License and redistribution

QubeVM is GPL-3.0. Preserve the license, include the pinned source and any Bekroid integration modifications in the corresponding-source distribution, and provide required notices for the VM edition. See `THIRD_PARTY_NOTICES.md`.

