# Bek VM Android Engine — Integration and Acceptance Record

This document tracks the QubeVM integration and the remaining proof required before Bek VM can be called device-tested.

## Integrated in the development branch

- QubeVM source is pinned to `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`.
- The official ARM64-host QubeVM release package is downloaded and SHA-256 verified during the CI build.
- The QubeVM Android library is included in the `vm` product flavor.
- ARM64-host QEMU native libraries are packaged in the APK.
- Bekroid's `BekVmActivity` selects the AArch64 guest and loads the matching native library.
- The merged VM manifest removes QubeVM's broad all-files storage permission.
- The APK is Android 11/API 30+ and ARM64-host only.

## Build verification already completed

- [x] Pinned source checkout and release checksum verification.
- [x] Native library extraction and packaging.
- [x] Android VM APK compilation.
- [x] APK signature and zip alignment checks.
- [x] Package ID and minimum SDK metadata checks.

These checks prove the APK builds and contains the required native libraries. They do not prove that Android can load the libraries on the target tablet or that a guest boots.

## Physical-device acceptance tests still required

1. Install the VM APK on the Android 14 ARM64 tablet.
2. Open Bek VM from the Bekroid desktop.
3. Confirm the QubeVM manager opens without crashing.
4. Confirm the ARM64 QEMU library loads and the VM log is written to app-private storage.
5. Create a small ARM64 Linux guest using a known-good boot image.
6. Boot to a guest login prompt.
7. Verify touch/keyboard input and guest display.
8. Shut down cleanly; confirm the guest process exits.
9. Restart the app and verify the guest profile and virtual disk remain available.
10. Test pause/resume, rotation, low-memory behaviour, thermal load and network isolation.

## Safety and storage boundaries

- Store guest disks in app-private storage by default.
- Use Android's Storage Access Framework for user-selected boot images.
- Never expose Android system partitions or physical host disks to a guest.
- Validate image size and free space before copying.
- Use bounded guest RAM/CPU defaults and explain performance limits.
- Do not enable bridged networking or external QMP access by default.
- Keep the VM edition experimental until the physical-device acceptance tests pass.

## Definition of done

Bek VM is device-verified only after a known-good ARM64 guest boots and shuts down on the target tablet, display/input work, private virtual-disk persistence is confirmed, and app lifecycle/resource tests pass.
