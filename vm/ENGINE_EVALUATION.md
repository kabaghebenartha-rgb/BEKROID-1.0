# Bek VM Android engine evaluation

Updated: 2026-12-01

## Decision

Do not ship a fake "Start VM" action and do not copy a third-party emulator into the app without a source, build, license, ABI, and security review.

The first candidate for a technical spike is [QubeVM](https://github.com/rhn-1k/QubeVM), a QEMU-based Android VM project. Its checked-in developer guide and Gradle module configuration currently state:
- Android 11+ / minSdk 30.
- Android NDK r30 and JDK 17; the documented native build uses Meson/Ninja and a Linux build host.
- ARM64 host support is documented; the guide says x86_64 host builds are not yet supported.
- QEMU 11.1.3 and 7.2.22 native libraries are built as Android shared libraries.
- 2 GB RAM minimum in the public README, with more needed for larger guests.
- Software TCG is the default on stock Android; KVM requires a compatible custom kernel/device node and is not available by default.
- GPL-3.0 licensing.

**Compatibility blocker:** Bekroid Android currently targets minSdk 23, while QubeVM's Android library and app modules declare minSdk 30. Raising Bekroid's minSdk to 30 would exclude Android 10 devices. Do not force-merge the library manifest or claim compatibility. First test whether a separately gated engine module can be integrated without raising the base app's minimum Android version; otherwise evaluate a different backend or an explicit Android 11+ edition.

These are upstream project statements, not Bekroid compatibility guarantees. Before integration, verify the pinned source revision, ABI outputs, dependencies, security posture, GPL source/notice obligations, and reproducible CI build.

## Device compatibility policy

Bekroid must detect and explain host capability before allowing a VM to start:
- Android API level and 64-bit ABI.
- Available RAM and storage.
- Whether a compatible acceleration interface is actually available.
- Guest architecture versus host architecture.

On devices without KVM, x86_64 guests will use software emulation if the chosen engine supports it. This can be slow and can make a desktop guest impractical on low-memory phones. Do not promise Windows-class performance.

## Integration stages

1. Audit upstream source and license obligations; preserve notices and provide corresponding source as required.
2. Build the engine for arm64-v8a in a separate CI job, with reproducible dependency versions.
3. Add a JNI/native service boundary and a separate VM process where feasible.
4. Add private app storage for virtual disks; never write guest images to Android system partitions.
5. Implement start/stop, pause/resume, console/display, keyboard/touch, and log capture.
6. Add user-mode NAT networking only after isolation and resource limits are tested.
7. Test a small Linux guest on emulator and physical devices before supporting Bekroid PC OS.
8. Keep the Start control disabled until the actual backend and boot path pass tests.

## Current implementation status

The Android app has a VM profile manager only: it saves profile settings and a selected document URI. It does not include QEMU, create virtual disks, run a guest process, or boot an ISO.

## Confirmed first test device: Pad Q17 Air

User-provided device screenshots confirm this test profile:
- Android 14.
- 8 GB RAM and 128 GB storage.
- MediaTek MTK6750V, 8 × ARM Cortex-A53 up to 1.508 GHz.
- 64-bit ARMv8-A; supported 64-bit ABI is arm64-v8a (also reports 32-bit ARM ABIs).

This satisfies the Android 11+ and ARM64 baseline stated by the QubeVM candidate, so the Android-version/ABI mismatch is not a blocker for this particular tablet. It does not establish that QubeVM will build, run, or boot a guest on this device. The Cortex-A53 CPU is modest; software-emulated x86_64 guests may be slow. The screenshots do not establish KVM availability, so acceleration must be detected at runtime rather than assumed. Keep the base app's broader Android compatibility policy unchanged.
