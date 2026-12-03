# Bekroid Unified APK Architecture

**Status:** Approved product direction; implementation plan pending review  
**Date:** 2026-12-03

## Product decision

Bekroid is delivered to the tablet as **one Android APK and one installed application**. That APK contains both user-facing modes:

1. **Bekroid Android Mode** — the PC-style desktop environment that runs directly on Android.
2. **Bekroid PC Mode** — the actual Bekroid Linux PC operating system booted as a guest inside the VM engine bundled in the same APK.

The user does not install a separate QubeVM app or a second Bekroid APK to use PC Mode.

## Architecture

- Android Mode remains an Android application running on top of Android; it does not replace the Android kernel or firmware.
- Bekroid PC Mode uses the integrated QEMU/QubeVM engine. The VM engine and Bekroid PC OS guest image are delivered as parts of the same Bekroid APK.
- The tablet build uses an **ARM64/AArch64 guest image** on an ARM64 Android host. This avoids unnecessary cross-architecture emulation.
- The PC release uses an **x86_64 bootable image** built from the same Bekroid PC OS source for compatible laptops and desktops.
- The APK may unpack its compressed ARM64 guest image into Bekroid's private app storage on first launch. This remains one installed app and requires no second APK.
- The PC OS guest must have a persistent virtual disk. Temporary initramfs-only boot is a bring-up test, not the final PC Mode storage design.
- Android and PC Mode share Bekroid branding, mode navigation, app entry points and carefully permissioned file exchange. They do not share one binary or assume that Android APIs exist inside Linux.

## Device and compatibility baseline

- Primary tablet target: Android 14, ARM64.
- The VM-enabled APK currently has minSdk 30 (Android 11+) because the selected QubeVM Android library requires Android 11 or newer.
- Detect host ABI, RAM, available storage, /dev/kvm access and supported display/input features at runtime.
- Use conservative VM defaults. On stock Android without accessible KVM, QEMU uses software TCG and may be slow.
- Never promise that every guest OS or Windows desktop application runs well on the tablet.
- Keep Android Mode and its compatibility separate from PC Mode's VM requirements.

## PC OS build outputs

Build the same Bekroid PC OS source for two targets:

- **ARM64 guest:** for the VM bundled in the Android APK. Initial milestone: a persistent, bootable Linux guest; next milestone: graphical Bekroid desktop and apps.
- **x86_64 PC image:** for QEMU testing first, then compatible physical laptops/desktops after separate hardware validation. It is not installed onto the Android tablet.

## Licensing and security

- Preserve QubeVM and QEMU license notices and comply with the applicable GPL source-distribution obligations.
- Keep VM images and writable virtual disks in app-private storage by default.
- Use Android's Storage Access Framework for user-selected files; do not request broad all-files access.
- Never expose Android system partitions or physical disks to the guest.
- Use user-mode networking by default; do not enable bridged/TAP networking or external QEMU monitor access by default.
- Validate image checksums, available storage and image sizes before extraction or boot.
- Keep the VM visibly experimental until a real ARM64 guest boots, displays, accepts input, shuts down and preserves its disk on the target tablet.

## VM process isolation

The QubeVM engine's `MachineService` calls `System.exit(0)` after a guest stops to unload native QEMU libraries. Running that service in Bekroid's main Android process could terminate the entire desktop application when PC Mode shuts down.

- Keep Bekroid Android Mode and `MainActivity` in the normal application process.
- Run the QubeVM manager, guest display, VM settings/virtual-key activities and `MachineService` together in a private Android process such as `:bekvm`. They must share one VM process because QubeVM uses process-local static machine/controller state.
- Verify that stopping a guest terminates only the VM process and returns the user to the still-running Bekroid Android desktop.
- Keep all persistent state in app-private files/preferences or explicit IPC; do not rely on static fields shared across processes.

## Unified user experience

- One Bekroid launcher and one app installation.
- A clear Android Mode / PC Mode switch within Bekroid.
- Android Mode opens the existing desktop shell.
- PC Mode starts the preconfigured Bekroid PC OS guest; users should not need to manually locate an ISO for the built-in system.
- Provide full-screen guest display, touch input, keyboard support, clean shutdown and a return path to Android Mode.
- Share files only through an explicit Bekroid shared folder or Android document picker.

## Release evidence

A successful APK build is not proof of VM operation. Keep these gates distinct in the engineering records:

1. Source implemented.
2. CI build verified for the exact commit.
3. Automated tests verified.
4. Guest boot verified in desktop QEMU.
5. APK installed and VM engine loaded on the named physical tablet.
6. Bekroid PC OS guest booted and used on the tablet, including display, input, shutdown and disk persistence.
7. x86_64 image booted in BIOS and UEFI QEMU configurations; physical PC support only after real hardware tests.

## Current known blockers from the 2026-12-03 audit

- PR #1 is still a draft and is not merged into main. Review its complete diff before merging or basing further changes on it.
- The latest ARM64 PC OS QEMU job built the kernel and root filesystem but its boot test failed because the test command used an unsupported `-nic user,model=virtio-net-device` NIC model. The failure is in the test invocation; it does not establish that the guest kernel itself cannot boot.
- The latest Android VM APK build passed CI and uploaded an artifact, but the workflow warned that stable signing secrets are not configured. The artifact uses a temporary CI debug key and must not be treated as a safe update over a differently signed installation.
- The current PC OS guest artifact is not yet packaged as the default built-in PC Mode image in the APK.
- Physical tablet installation and guest boot have not yet been verified.
