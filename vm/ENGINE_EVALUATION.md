# Bek VM Android engine evaluation

Updated: 2026-12-01

## Decision

Do not ship a fake "Start VM" action and do not copy a third-party emulator into the app without a source, build, license, ABI, and security review.

The first candidate for a technical spike is [QubeVM](https://github.com/rhn-1k/QubeVM), a QEMU-based Android VM project. Its public project description states:
- Android 11 or newer.
- 64-bit ARM or x86_64 host.
- 2 GB RAM minimum, with more needed for larger guests.
- Software TCG emulation as the general fallback; KVM requires a compatible custom kernel/device node and is not available by default on stock Android.
- GPL-3.0 licensing.

These are candidate-project claims, not Bekroid compatibility guarantees. Before integration, verify the current source tree, release activity, ABI outputs, dependencies, security posture, license obligations, and whether the project can be built reproducibly in Bekroid CI.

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
