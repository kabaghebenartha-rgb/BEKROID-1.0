# Bek VM Android Engine Spike — Acceptance Plan

This spike is deliberately separate from the production Bekroid Android app. It must prove that an Android-compatible QEMU backend can be built for ARM64, loaded, started, controlled and stopped before any engine code is merged into the app.

## Host target

- Device class: Android 14 tablet, ARM64 (arm64-v8a), 8 GB RAM.
- CPU class: MediaTek MTK6750V / Cortex-A53.
- Android API baseline: preserve the app's Android 10+ minimum (API 29); the VM spike must not raise the base app's minimum SDK.
- Do not assume KVM or hardware acceleration exists. Detect acceleration at runtime and report the result.
- Expect x86_64 guest emulation to be slow on this ARM64 CPU; begin with a tiny Linux guest and conservative memory settings.

## Candidate evaluation gates

1. Pin the exact upstream source commit and record its license, notices and source-distribution obligations.
2. Build ARM64 native libraries in an isolated CI job using a documented Android NDK/toolchain.
3. Inspect the produced APK/AAR contents: ABI folders, JNI symbols, native dependencies, resources and manifest entries.
4. Review manifest/API requirements before integration. Do not merge a candidate Application class, broad storage permissions or service declarations blindly.
5. Keep the engine in an isolated module or test harness. Do not raise minSdk or change app permissions merely to make the candidate compile without an explicit compatibility review.
6. Load the native library in a minimal Android test app and capture a clear diagnostic if loading fails.
7. Start a tiny, known-good ARM64 Linux guest first; verify serial output, guest shutdown and cleanup.
8. Only after the ARM64 guest passes, test x86_64 emulation, display/input bridging, storage, networking and lifecycle behavior.
9. Test on the actual Pad Q17 Air. CI success alone is not device verification.
10. Integrate into Bekroid only after the preceding gates pass and the license review is complete.

## Safety and storage boundaries

- Store VM disks in app-private storage by default.
- Use Android's Storage Access Framework for user-selected ISO import; never request all-files access solely for VM boot.
- Never expose Android system partitions or physical host disks to a guest.
- Validate image size and free space before copying.
- Use bounded guest RAM/CPU defaults and explain performance limits.
- Keep Start disabled in the main app until a real guest boot test succeeds.
- Provide stop/cleanup behavior and prevent orphaned guest processes.

## Definition of done

The spike is complete only when a reproducible CI build produces ARM64 native artifacts, a minimal Android harness loads them, a known-good guest boots and shuts down, licensing/manifest/API reviews are recorded, and the same test passes on the target tablet. Until then, Bek VM remains a profile manager, not a working virtual machine.
