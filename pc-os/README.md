# Bekroid PC OS — Development Plan

Bekroid PC OS is a separate, Linux-based operating system project. It is not the Bekroid Android app and it does not replace Android on a phone.

## First target

Build a small, bootable x86_64 image for PC virtual machines and an ARM64 kernel/initramfs guest bundle for ARM64 virtual-machine testing. The first milestone is a safe proof of boot, not a daily-use operating system.

## Technology choices

- **Linux kernel:** hardware and process foundation.
- **Buildroot:** creates a reproducible minimal Linux root filesystem and toolchain.
- **BusyBox:** basic system commands and utilities.
- **Weston + Wayland (later milestone):** graphical desktop foundation.
- **Qt/QML (later milestone):** Bekroid desktop shell and built-in apps.
- **GitHub Actions:** cloud build automation so development can begin from a phone.

## Safety and compatibility

- The x86_64 ISO is for x86_64 virtual machines. The ARM64 kernel/initramfs bundle is for ARM64 virtual-machine experiments; it is not a standalone installer ISO.
- The first test must be in QEMU or another virtual machine.
- Do not write the image to a phone, phone storage partition, or a real PC disk.
- A downloaded ISO is only a file until someone deliberately boots it.
- Do not install to a real computer until the image has been tested and a separate, explicit installation guide exists.
- This project does not make an Android phone boot Bekroid PC OS.

## Milestones

1. **Project foundation:** document architecture, target hardware, build process, and safe testing rules.
2. **Minimal boot image:** configure Buildroot for x86_64 and produce a bootable test image in CI.
3. **System identity:** add Bekroid branding, startup banner, user account, and basic utilities.
4. **Graphical desktop:** add a lightweight Wayland desktop and Bekroid shell.
5. **Built-in apps:** add Bek Files, Bek Settings, Bek Terminal, Bek Notes, and a browser entry point.
6. **Networking and updates:** add network tools and a safe update mechanism.
7. **Release testing:** verify boot in a virtual machine, document limitations, then publish a clearly labelled test image.

## Current status

The CI workflow builds an x86_64 Buildroot ISO and runs two QEMU smoke tests: direct kernel/initramfs boot and complete ISO boot through GRUB. A separate ARM64 job builds a Linux `Image` plus initramfs and smoke-tests it with `qemu-system-aarch64`. Both architectures check for init startup on the serial console. These targets are not confirmed until their workflow jobs pass. A downloadable preview is only considered ready after the workflow succeeds and its artifact is inspected. This is a minimal Linux boot milestone, not yet the graphical Bekroid desktop or a daily-use PC operating system.

## Download expectations

- A future ISO is intended for compatible PCs and virtual machines.
- A future source ZIP contains the project source and build configuration.
- The Android APK remains a separate app that runs inside Android.
