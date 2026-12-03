# Bekroid Task 1 — Baseline Review (2026-12-03)

## Scope and branch

- Repository: `kabaghebenartha-rgb/BEKROID-1.0`
- Original development branch: `bekroid/download-engine-fix`
- Original reviewed branch head: `e5f4528ef30041d334588f8dcb2935876bffb9e5`
- Isolated implementation branch created from that exact commit: `bekroid/unified-one-apk-implementation`
- Main branch base: `fc7e748dae8b53563c8880907e6386f4e6f9a678`
- Existing PR #1: open, draft, not merged.
- PR #1 currently reports 26 changed files (this count includes the architecture and implementation documents added during this planning phase). The original source change set must be reviewed as a whole; do not merge it blindly.

## Android baseline

- The VM-enabled build uses product flavor `vm` and application ID `com.bekroid.android.vm` (the base Android application ID is `com.bekroid.android`).
- VM flavor minSdk is API 30 (Android 11+), targetSdk 35, versionCode 12, versionName 0.10.2.
- The standard main-branch APK remains minSdk API 23. The VM APK is therefore a separate installable package during the testing phase and can coexist with the older standard app. The PC Mode guest does not require a second APK or separate QubeVM app.
- Native QEMU host libraries currently packaged only for `arm64-v8a`; it is not a multi-ABI universal APK despite the workflow's historical name.
- The VM activity subclasses QubeVM's `QubeActivity`, selects AArch64 and loads the matching native library. It checks whether `/dev/kvm` is readable/writable; otherwise software emulation is expected.
- MainActivity currently opens the QubeVM manager. The user must still choose guest boot media manually.
- Current app assets include QEMU version and QubeVM license/version notices, but no Bekroid PC OS ARM64 guest image. Therefore the approved one-tap built-in PC Mode is not yet implemented.
- QubeVM source is pinned to `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`; its matching release APK SHA-256 is checked by `vm/prepare-qubevm.sh`.
- The VM integration removes the library's broad all-files permission and redirects storage to app-specific storage. The pinned QubeVM library manifest declares `MachineService` as `foregroundServiceType=dataSync` and declares `FOREGROUND_SERVICE_DATA_SYNC`, but the service actually runs a long-lived guest VM. Android's official API 34+ guidance describes `dataSync` for data-transfer work; this is a service-type mismatch to resolve. Evaluate `specialUse` with its type-specific permission and required `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` explanation, and document the Google Play declaration/review implications before release.
- No dedicated Android unit-test or instrumentation-test source files were found in the current tree. The Android CI workflow provides a build/package verification, not a behavioural test suite.

## Android CI evidence

Existing successful build run:
- Run: https://github.com/kabaghebenartha-rgb/BEKROID-1.0/actions/runs/47083522095
- Source commit: `c41569006338198b372a240756169018df9604f3`
- Job: successful; QubeVM preparation, Gradle VM APK build, signature verification, alignment, package metadata verification and artifact upload all passed.
- APK artifact: `bekroid-android-11plus-universal-apk`, 45,462,390 bytes.
- Package: `com.bekroid.android.vm`
- minSdk: 30; targetSdk: 35.
- APK SHA-256 from the job log: `445a4adc96bf8c62d4167c866fd22319c26bfa323ee9e78e7f7eaad12a51800a`.
- Signer certificate SHA-256: `864e673c6404073e7d89645bc0efecce77641ba7aea5e4b2e4a50c4c8b900bd7`.
- Signing warning: stable signing secrets are not configured. The artifact uses the temporary CI Android debug key. Do not present it as update-safe over an APK signed by a different key.
- This run is for the source commit above, before the planning-only documentation commits. A rerun for the isolated implementation branch was started as run 47163068093 and was still in progress at the time of this report.

## PC OS CI evidence

Existing run:
- Run: https://github.com/kabaghebenartha-rgb/BEKROID-1.0/actions/runs/47081325869
- Source commit: `5173a99319679a4ca2098848aa8d47e99109d391`.
- x86_64 job: passed kernel/initramfs boot, complete GRUB ISO boot, image verification and artifact upload.
- ARM64 job: Buildroot kernel and initramfs compilation passed; QEMU boot test failed before guest boot because the command used `-nic user,model=virtio-net-device`, and QEMU reported `Unsupported NIC model: virtio-net-device`.
- First corrective experiment should remove networking from the basic boot test; add networking separately with a QEMU-supported `-netdev` plus `-device` combination after basic guest boot is proven.
- The ARM64 job currently produces a kernel plus initramfs only, not a persistent virtual disk image.
- The x86_64 PC OS is a minimal text-console Buildroot image, not yet a graphical desktop or daily-use PC OS.

## Main code and workflow findings

- `app/build.gradle.kts`: VM flavor uses `.vm` applicationId suffix and API 30 minimum.
- `app/src/vm/AndroidManifest.xml`: removes broad storage permission and registers the QubeVM application/manager activity.
- `app/src/vm/java/com/bekroid/android/vm/BekVmActivity.java`: selects AArch64 guest and loads QEMU library.
- `app/src/main/java/com/bekroid/android/MainActivity.kt`: VM entry currently opens the manager, not a preconfigured Bekroid PC OS guest.
- `vm/prepare-qubevm.sh`: clones pinned QubeVM source, applies integration adjustments, verifies release checksum and extracts ARM64 native libraries.
- `.github/workflows/build-apk.yml`: builds VM APK and checks package/signature/alignment; no stable signing key is currently configured.
- `.github/workflows/build-pc-os.yml`: x86_64 job passes on the inspected run; ARM64 boot test has the NIC invocation failure.

## Safety and compatibility

- Android 14 is the target specified by the user. Actual physical tablet installation, ABI and resources still need to be verified on the device before making compatibility claims.
- The VM edition's API 30 minimum is compatible with Android 14 in principle, but this is not physical-device proof.
- Runtime KVM access is not assumed; TCG fallback may be slow.
- Keep VM images/disks app-private; use SAF for user-selected files; never expose Android system partitions or physical disks.
- Preserve QubeVM GPL-3.0 notices and corresponding-source obligations.

## Task 1 outcome

Baseline code and CI evidence have been inspected. The isolated implementation branch is created. No production source code has been changed. No merge has been performed. The baseline Android build verification is supported by successful run 47083522095 on the unchanged Android source commit. A later rerun on the isolated branch was queued/in progress while documentation and CI test scripts were being added; it is supplemental and not used to claim physical-device verification.
