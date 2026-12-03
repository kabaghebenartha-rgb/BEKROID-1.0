# Bekroid Task 2 Research Notes — ARM64 Guest Boot and Android 14 VM Service

Date: 2026-12-03

## 1. ARM64 Buildroot guest image

Pinned source inspected:
- Buildroot 2026.08.2 AArch64 QEMU defconfig: https://raw.githubusercontent.com/buildroot/buildroot/2026.08.2/configs/qemu_aarch64_virt_defconfig
- Matching Buildroot board run instructions: https://raw.githubusercontent.com/buildroot/buildroot/2026.08.2/board/qemu/aarch64-virt/readme.txt

Findings:
- `qemu_aarch64_virt_defconfig` selects `BR2_TARGET_ROOTFS_EXT2=y` and `BR2_TARGET_ROOTFS_EXT2_4=y`; it generates `rootfs.ext4`.
- The documented boot uses `root=/dev/vda rootwait console=ttyAMA0`.
- The root disk is attached with `-drive file=output/images/rootfs.ext4,if=none,format=raw,id=hd0` and `-device virtio-blk-device,drive=hd0`.
- The documented user-mode network pairing is `-netdev user,id=eth0 -device virtio-net-device,netdev=eth0`.

Decision:
- Use the Buildroot ext4 image as the first writable root disk, not an initramfs-only guest.
- Keep the Linux kernel image separate from the root disk. Package both compressed in the APK; extract them into app-private storage on first start.
- Create the default working disk as a private writable copy of the packaged baseline. Never modify the APK asset itself.
- Preserve existing user disk across restarts and app updates. Do not overwrite a disk merely because a new APK includes a newer baseline; implement versioned migration/backup rules first.
- Boot-test without networking first; add a separate network test with the documented virtio-mmio device pairing.

## 2. Root cause of the current ARM64 CI failure

Current workflow incorrectly uses:
```
-nic user,model=virtio-net-device
```

The QEMU log says:
```
Unsupported NIC model: virtio-net-device
```

The QEMU ARM platform documentation and Buildroot's own pinned defconfig instructions show `virtio-net-device` as a guest device, paired with a separate `-netdev user,id=eth0` backend. It is not the value to pass as `-nic model=`.

References:
- QEMU ARM system emulator: https://www.qemu.org/docs/master/system/target-arm.html
- QEMU network emulation: https://www.qemu.org/docs/master/system/devices/net.html
- Buildroot AArch64 QEMU run instructions: https://raw.githubusercontent.com/buildroot/buildroot/2026.08.2/board/qemu/aarch64-virt/readme.txt

## 3. Android 14 foreground service type

Pinned QubeVM manifest:
- https://github.com/rhn-1k/QubeVM/blob/7723b0feaab3b24a62b0c2da6959ce02adbd8f86/qube-android-lib/src/main/AndroidManifest.xml

It declares:
- `MachineService` with `android:foregroundServiceType="dataSync"`.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_DATA_SYNC` permissions.

The service source shows it owns a QEMU execution thread and keeps the VM running; this is not a data-transfer service.

Official Android 14 guidance:
- https://developer.android.com/about/versions/14/changes/fgs-types-required

The `dataSync` type is described for data upload/download, backup/restore, import/export and similar transfer tasks. Android's `specialUse` type covers valid foreground-service use cases not covered by the predefined types. It requires:
- `FOREGROUND_SERVICE_SPECIAL_USE` permission.
- `android:foregroundServiceType="specialUse"` on the service.
- `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` property explaining the use case.
- For Google Play distribution, declaring the type and justification in Play Console app content and undergoing policy review.

Decision:
- Before release, override QubeVM's VM execution service to `specialUse` only after verifying the service is genuinely a user-started, long-running guest VM and no standard type applies.
- Keep downloads on `dataSync` only if there is a distinct transfer service that meets that type's intended use.
- Verify the merged manifest and actual Android 14 runtime service start. Do not assume that a successful Gradle build proves the service starts.
- Document that Play distribution may require special-use review. Sideload testing does not remove Android's platform requirements.

## 4. Device and performance

- Primary target remains the user's Android 14 tablet.
- Confirm host ABI, free storage, RAM, CPU and KVM access on the physical device before setting defaults.
- Use one virtual CPU and conservative guest RAM initially. Do not assume KVM is available.
- TCG fallback may be slow; provide clear warnings and a safe stop/shutdown path.
