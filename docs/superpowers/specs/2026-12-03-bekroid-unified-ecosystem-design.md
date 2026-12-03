# Bekroid Unified Ecosystem — Design Specification

**Date:** 2026-12-03  
**Status:** User-approved direction; implementation is staged and evidence-gated.

## Intent

Build Bekroid as one connected product. The Android tablet APK must contain both Bekroid Android Mode and Bekroid PC Mode. Android Mode is the PC-style desktop environment running on Android. PC Mode boots the real Bekroid PC operating system as a guest through the VM engine integrated into that same APK. The same Bekroid PC OS project must also produce a bootable image for a compatible x86-64 laptop or desktop.

## Goals

1. One Android APK contains the Android desktop shell, integrated VM engine, and both mode entry points.
2. Android Mode provides a polished tablet desktop: Start menu/search, taskbar, desktop icons, app windows, files, browser, downloads, settings and app access.
3. PC Mode boots a real Bekroid PC OS guest, not a decorative screen or a second installed app.
4. Bekroid PC OS has an ARM64 guest build for the ARM64 tablet and an x86-64 bootable image for future PC hardware. Keep shared userspace and product identity where technically practical.
5. Files, compatible app experiences, downloads, settings, design language and navigation feel like one ecosystem.
6. The user performs one joined end-to-end acceptance test of the product. Developers may still run smaller automated checks to locate defects; those checks do not become separate user testing projects.
7. Deliver a verified Android APK and, when the PC image gates pass, a separately bootable PC image.

## Non-goals and boundaries

- Bekroid Android does not replace Android, flash firmware, or boot the tablet hardware.
- Bekroid PC Mode runs as a guest inside the Android app; it is not a native tablet boot.
- The x86-64 PC image is intended for compatible PCs. On the ARM64 tablet it requires cross-architecture emulation and may be slow. The ARM64 guest is the tablet target.
- Do not promise Windows-level speed, universal guest compatibility, or zero defects.
- Do not write PC OS images to Android system partitions or physical disks during tablet testing.
- A build passing CI is not proof of physical-device installation or VM guest boot.

## Approaches considered

### A. One Android APK with two integrated modes — selected

One APK contains the Bekroid desktop shell and ARM64-host QEMU engine. A PC Mode setup/OS manager provisions the ARM64 Bekroid PC OS guest inside the same app. The same PC OS source also builds an x86-64 bootable image for a future laptop/desktop. This matches the user's explicit requirement and avoids a second Android app.

### B. Separate Android and VM apps — rejected

This would split the experience and require switching between apps. It does not meet the one-APK requirement.

### C. Android desktop only, with the PC OS kept external — rejected

This would not let the Android APK run Bekroid PC Mode and would make the VM a separate project rather than an integrated feature.

## Architecture

### Android APK

- Existing Kotlin Android application and desktop shell remain the Android host.
- The VM-enabled APK uses the ARM64 QubeVM/QEMU native libraries already packaged by the development branch.
- Android Mode and PC Mode are explicit modes in the same app shell.
- PC Mode opens a managed guest session through the embedded VM engine. The app owns guest provisioning, image version/checksum, private storage, lifecycle, error reporting and return-to-Android-mode flow.
- The guest OS image may be fetched by an in-app first-run setup/download so the APK does not need to contain a large disk image. It remains an integrated Bekroid component, not a second app or a separate user-managed project.
- VM disks and runtime data stay in app-private storage by default. User-selected boot media uses Android's Storage Access Framework.

### Bekroid PC OS

- Buildroot creates reproducible Linux images.
- ARM64 guest target is for the tablet VM.
- x86-64 ISO is for future conventional PCs and PC virtual machines.
- The current minimal Buildroot/BusyBox boot is a foundation only. A graphical Bekroid desktop is a later required milestone, using a lightweight Wayland/Weston and Qt/QML direction after the boot and display path is verified.
- QEMU serial boot tests are necessary but not sufficient; the Android-hosted guest must also be tested through the embedded VM engine.

### VM performance

- Detect /dev/kvm at runtime. Use KVM only if actually accessible.
- Use conservative guest CPU/RAM defaults and report software-emulation limitations.
- First physical guest acceptance target: small ARM64 Linux guest, then the Bekroid ARM64 guest.
- Do not enable privileged bridged networking or expose VM management sockets by default.

### Downloads and app access

- Maintain one Bekroid download/file experience across modes where platform APIs permit.
- Respect HTTP/HTTPS validation, user permissions, Android package installation confirmation, provider restrictions and DRM.
- Bek Store remains a curated app-access layer unless a compliant independent app catalogue is implemented.

## Target device and constraints

- Target: Pad Q17 Air tablet, reported Android 14, ARM64 (arm64-v8a), 8 GB RAM and 128 GB storage.
- QubeVM integration currently requires Android 11/API 30 or newer and ARM64 native libraries.
- Physical KVM availability and real-world guest performance remain unknown until checked on the tablet.
- Preserve the current development branch and review the open draft PR before any merge. Do not merge blindly.

## Current repository evidence (2026-12-03)

- Development branch: bekroid/download-engine-fix; it is 115 commits ahead of main.
- Draft PR #1 contains the QubeVM integration and is not merged.
- Android VM APK CI run 47083522095 passed build, QubeVM preparation, APK signature/alignment and package metadata checks. No physical tablet boot is proven.
- PC OS x86-64 build and both QEMU boot checks passed in run 47081325869.
- The ARM64 PC OS job in that run failed because -nic user,model=virtio-net-device is rejected as an unsupported NIC model. Buildroot's AArch64 virt example uses an explicit -netdev user,id=eth0 plus -device virtio-net-device,netdev=eth0 configuration.
- The current Android VM screen opens the QubeVM manager but does not yet provide a one-action Bekroid PC Mode setup and boot flow.
- The PC OS is currently a minimal console Linux preview, not the finished graphical desktop.
- The current APK build is ARM64-host only despite the workflow's historical “universal” name.

## Quality and release gates

Use these labels honestly:
1. Implemented — source code exists.
2. Build-verified — exact commit builds.
3. Automated-test verified — relevant automated checks pass.
4. Emulator/QEMU-verified — expected behavior passes in the relevant virtual machine.
5. Device-verified — named physical hardware and Android version pass.

A complete user acceptance journey should cover: install the single APK; launch Android Mode; open PC Mode; provision/download the Bekroid guest image; create or initialize the VM; boot the actual guest desktop; test display, touch/keyboard, storage, networking and shutdown; return to Android Mode; verify shared files/downloads and app state; then repeat after app restart. Test the x86-64 ISO in QEMU using BIOS and UEFI before any future real-PC test.

## Calls left to the implementer

- Use the current development branch as the working base; preserve existing work and avoid blind merging.
- Keep ARM64 and x86-64 builds in the same PC OS source tree with architecture-specific outputs.
- Keep the VM engine and PC Mode inside the one APK; use an in-app guest image setup/download if bundling the full image would make APK delivery impractical.
- Prioritize a real bootable guest and complete integrated user journey before visual polish that does not improve functionality.


## Additional integration findings from pinned QubeVM source

- QubeVM's MachineService ends its VM thread by calling System.exit(0) to unload native libraries. The current merged manifest does not isolate BekVmActivity, QubeQGEActivity and MachineService into a VM-only process. PC Mode must isolate all QubeVM UI/service components into one dedicated Android process, or use another proven lifecycle design, so guest shutdown cannot terminate the Android desktop process. Test that Android Mode survives PC Mode shutdown.
- QubeVM's service currently declares foregroundServiceType=dataSync. Android 14 requires a foreground-service type that accurately describes the service's use case. Review the official service-type definitions and Play policy before selecting a type; specialUse is only a candidate if no other defined type fits and its subtype is accurately declared. Do not change this by guesswork.
- Pinned QubeVM APIs support ARM64 guest configuration: MachineController has package-private createVM(String), Machine exposes setArch(Config.Arch), and package-private setters exist for machine type, CPU, CPU count, RAM, kernel, initrd, boot arguments, graphics and network. QubeActivity exposes startVM(). A small adapter in the same Java package may be required to provision a Bekroid guest without duplicating QubeVM internals.
