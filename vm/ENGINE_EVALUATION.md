# Bek VM Android engine evaluation

Updated: 2026-12-01 (upstream rechecked at commit `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`)

## Decision

Do not ship a fake "Start VM" action and do not copy a third-party emulator into the app without a source, build, license, ABI, and security review.

The first candidate for a technical spike remains [QubeVM](https://github.com/rhn-1k/QubeVM), a QEMU-based Android VM project. Its latest upstream commit at the time of this check is `7723b0feaab3b24a62b0c2da6959ce02adbd8f86` (commit message `v7.1.6`, 28 Nov 2026). The checked-in developer guide and Gradle module configuration state:

- QubeVM Android library and app modules both declare Android 11+ / minSdk 30.
- Native build requirements: Android SDK 37, Android NDK r30 (clang), JDK 17, Meson, Ninja, and a Linux build host.
- ARM64 Android host builds are documented. The guide still warns that x86_64 host builds may produce corrupted output; the first Bekroid experiment must target `arm64-v8a`.
- The guide describes QEMU 11.1.3 (and a 7.2.22 option), with guest backends selected at native build time. The latest guide now describes a single multi-guest APK per host architecture, rather than the older separate guest-architecture app modules.
- The library module depends on AndroidX and Material components and has its own manifest/resources/Java code; this is not a drop-in native .so alone.
- QubeVM is GPL-3.0. Source and notice obligations must be reviewed before redistributing an integrated build.
- The public README previously documented 2 GB minimum RAM; that is an upstream baseline, not a promise that a full desktop guest will run smoothly.

**Compatibility blocker:** Bekroid's base app targets minSdk 29 (Android 10), while QubeVM's Android library module declares minSdk 30. Raising Bekroid's minSdk to 30 would exclude Android 10 devices. Do not force-merge the library manifest or claim compatibility. Keep Bekroid's base app at minSdk 29. Evaluate a separate Android 11+ companion/optional engine or an alternative backend; do not let the QubeVM candidate raise the base app's minimum to API 30.

The upstream developer guide is the build recipe, not proof that the library can be safely embedded in Bekroid. Source inspection at the pinned revision shows the library contains a substantial Android application framework, not just a clean engine API: `VMExecutor` is package-private, `MachineController` owns a singleton and starts a `MachineService`, and the manifest declares `QubeApplication` as the application class. Its manifest also requests `MANAGE_EXTERNAL_STORAGE`, network and Wi-Fi state/change permissions, wake lock, foreground-service permissions, and notification permission. Bekroid must not blindly merge these declarations or adopt QubeVM's application class. The broad storage permission is especially unsuitable as a default; the integration must use Bekroid's Storage Access Framework and app-private storage unless a narrowly justified feature requires otherwise. The engine service, activity lifecycle, JNI entry points, display surface, and storage paths need a deliberate adapter design.\n\nThe first experiment should pin the source revision, build only the ARM64 host libraries in CI, inspect the Java/Kotlin-facing API and manifest, then create a small isolated Android integration test. Do not bundle or launch the separate QubeVM APK and call that an embedded VM. Before integration, verify native outputs and dependencies, audit security, satisfy GPL-3.0 source/notice obligations, and make the build reproducible.

## Base app compatibility policy

The Bekroid Android app minimum is Android 10 (API 29). Android 10 devices must retain the desktop shell, app shortcuts, browser, downloads and file access. VM support is a separate capability: the QubeVM candidate requires Android 11/API 30 and cannot be a mandatory dependency of the API 29 base app. Any VM backend must be isolated behind runtime/API capability checks or supplied as a separate Android 11+ companion build. Do not silently drop Android 10 support to make a VM library compile.

## Device compatibility policy

Bekroid must detect and explain host capability before allowing a VM to start:
- Android API level and 64-bit ABI.
- Available RAM and storage.
- Whether a compatible acceleration interface is actually available.
- Guest architecture versus host architecture.

On stock Android without accessible KVM, x86_64 guests generally rely on software translation/emulation when supported. This may be slow on modest CPUs. Do not promise Windows-class performance. Keep guest resource limits conservative and show a warning before starting.

## Integration stages

1. Pin and audit upstream source and license obligations; preserve notices and provide corresponding source as required.
2. Build QubeVM native libraries for `arm64-v8a` in a separate CI job with pinned toolchain/dependency versions.
3. Inspect and adapt its Android library module, manifest, resources, and Java API; do not import the separate app module as Bekroid's UI.
4. Prove that the library can coexist with Bekroid's minSdk 23 app without breaking Android 10 support. If not, isolate the VM feature in an Android 11+ product flavor/module or select another backend.
5. Add a JNI/native service boundary and a separate VM process where feasible.
6. Add private app storage for virtual disks; never expose Android system partitions or arbitrary host paths to a guest.
7. Implement start/stop, pause/resume, console/display, keyboard/touch, and log capture.
8. Add user-mode NAT networking only after isolation and resource limits are tested.
9. Test a small Linux guest on emulator and physical devices before supporting Bekroid PC OS.
10. Keep the Start control disabled until the actual backend and boot path pass tests.

## Current implementation status

The Android app has a VM profile manager only: it saves profile settings and a selected document URI. The readiness panel separately reports the Android 10+ app baseline, the candidate engine's Android 11+ requirement, 64-bit ABI, CPU count, RAM and whether /dev/kvm is accessible. It does not include QEMU, create virtual disks, run a guest process, or boot an ISO. The VM start action must remain unavailable until the engine is integrated and a guest boot is verified.

## Confirmed first test device: Pad Q17 Air

User-provided device screenshots confirm:
- Android 14.
- 8 GB RAM and 128 GB storage.
- MediaTek MTK6750V, 8 × ARM Cortex-A53 up to 1.508 GHz.
- 64-bit ARMv8-A; supported 64-bit ABI is `arm64-v8a` (also reports 32-bit ARM ABIs).

This meets QubeVM's stated Android-version and ARM64 host baseline, but does not establish that QubeVM will build, run, or boot a guest on this tablet. The Cortex-A53 CPU is modest; software-emulated x86_64 guests may be slow. The screenshots do not establish KVM availability, so acceleration must be detected at runtime rather than assumed. Keep the base app's Android 10+ compatibility policy unchanged.
