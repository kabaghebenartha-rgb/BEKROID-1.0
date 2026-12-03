# Bekroid baseline audit — 2026-12-03

## Scope and exact baseline

- Repository: `kabaghebenartha-rgb/BEKROID-1.0`
- Main base commit: `fc7e748dae8b53563c8880907e6386f4e6f9a678`
- Draft PR #1 head: `e5f4528ef30041d334588f8dcb2935876bffb9e5`
- PR #1: open, draft, not merged; GitHub reports mergeable.
- Reviewed existing implementation branch: `bekroid/download-engine-fix`.
- A separate implementation branch already exists: `bekroid/unified-one-apk-implementation`; an Android CI run for the same PR head was in progress during this audit. Use this as the isolated implementation branch after confirming its head remains the reviewed commit.
- This audit is repository/CI review only. No production source code was changed and no PR was merged.

## PR #1 change inventory

The PR contains 26 changed files (not 22 as the original plan draft stated):

1. `.github/workflows/build-apk.yml`
2. `.github/workflows/build-pc-os.yml`
3. `QUALITY_AUDIT_2026-12-01.md`
4. `README.md`
5. `app/build.gradle.kts`
6. `app/src/main/AndroidManifest.xml`
7. `app/src/main/java/com/bekroid/android/MainActivity.kt`
8. `app/src/vm/AndroidManifest.xml`
9. `app/src/vm/java/com/bekroid/android/vm/BekVmActivity.java`
10. `build.gradle.kts`
11. `docs/superpowers/plans/2026-12-03-bekroid-one-apk-two-modes.md`
12. `docs/superpowers/plans/2026-12-03-bekroid-unified-ecosystem.md`
13. `docs/superpowers/specs/2026-12-03-bekroid-unified-ecosystem-design.md`
14. `documentation/BEKROID_UNIFIED_APK_ARCHITECTURE.md`
15. `pc-os/README.md`
16. `pc-os/desktop/README.md`
17. `pc-os/overlay/etc/hostname`
18. `pc-os/overlay/etc/issue`
19. `pc-os/overlay/etc/motd`
20. `pc-os/overlay/etc/os-release`
21. `settings.gradle.kts`
22. `vm/ANDROID_ENGINE_SPIKE.md`
23. `vm/ENGINE_EVALUATION.md`
24. `vm/README.md`
25. `vm/THIRD_PARTY_NOTICES.md`
26. `vm/prepare-qubevm.sh`

## Android APK evidence

Successful Android CI run: [47106555980](https://github.com/kabaghebenartha-rgb/BEKROID-1.0/actions/runs/47106555980), commit `e5f4528ef30041d334588f8dcb2935876bffb9e5`.

- Artifact: `bekroid-android-11plus-universal-apk`
- APK path in build: `app/build/outputs/apk/vm/debug/app-vm-debug.apk`
- Artifact ZIP size: 45,462,389 bytes.
- APK SHA-256: `7887d4f4a711bf4d5bd0771c36e347246bd9ba4d86cdc623af9d6cc189a815dc`
- Package: `com.bekroid.android.vm`
- Version: `0.10.2` (versionCode 12)
- minSdk: API 30 (Android 11+)
- targetSdk: API 35
- Compile SDK: API 35
- APK signature certificate SHA-256: `0ebd5a4b9da0259d980cad17142487b27ce6611fd46d3fece72410908379460e`
- Signature is Android Debug; stable signing secrets were not configured. This test artifact must not be assumed update-compatible with another signing key.
- QubeVM native preparation, Gradle assemble, APK signature verification, zip alignment, metadata checks and artifact upload all passed.
- Workflow builds only the VM flavor. Despite the word "universal", the native QEMU host libraries are ARM64-only; the artifact is not a universal multi-ABI APK.
- The workflow does not run `gradle test` or instrumentation tests. The repository tree has no Android `test/` or `androidTest/` source files at this baseline.

## Android integration findings

- The desktop shell and QubeVM/QEMU manager are compiled into the same VM-flavor APK.
- VM manager activity is registered in the VM manifest and opened from the Android desktop.
- The VM activity selects AArch64 guest architecture and checks whether `/dev/kvm` is accessible; software TCG is used when KVM is not accessible.
- The VM manifest removes QubeVM's broad `MANAGE_EXTERNAL_STORAGE` permission.
- The VM profile screen still tells the user to create a guest and manually choose compatible boot media.
- **Not implemented yet:** bundled default Bekroid ARM64 PC OS guest payload, automatic first-run extraction, preconfigured Bekroid PC guest profile, persistent guest disk provisioned for that guest, or one-tap boot of Bekroid PC Mode.
- Therefore the current APK contains Android desktop + VM engine, but not yet the finished one-APK/two-mode experience.

## PC OS CI evidence

A completed PC OS workflow run exists on a related earlier commit, `28110a3f349944b245372ddf0732db382dcff07a`, on branch `bekroid/unified-ecosystem-phase1`: [47106689968](https://github.com/kabaghebenartha-rgb/BEKROID-1.0/actions/runs/47106689968).

- x86_64 job passed: Buildroot kernel/rootfs, serial boot smoke test, complete GRUB ISO boot test, ISO verification and artifact upload.
- ARM64 job passed: Buildroot kernel/initramfs, QEMU AArch64 boot smoke test reaching `bekroid-pc login:`, and artifact upload.
- Artifacts: `bekroid-pc-os-qemu-preview` (22,497,634 bytes) and `bekroid-pc-os-arm64-qemu-preview` (8,045,849 bytes).
- These are CI/QEMU boot checks for that exact commit only; not physical PC/tablet tests.
- The latest completed PC OS workflow for the reviewed PR head `e5f4528...` was not found during this audit. The older failing ARM64 workflow run `47081325869` is not the latest evidence; a later related commit passed.
- Current ARM64 workflow output is kernel + initramfs only, not a persistent virtual disk image. It must be extended before it can satisfy the final PC Mode guest requirement.

## Documentation conflicts to resolve

- `pc-os/README.md` still describes the PC OS as separate from the Android app and says Android does not boot the PC OS. That is outdated relative to the approved one-APK architecture: Android remains the host, while Bekroid PC OS will boot as a guest VM.
- `vm/README.md` correctly describes the current experimental VM manager but must be updated when the default guest is bundled.
- The Android workflow calls the ARM64-only APK "universal"; change the name to avoid misleading users.
- The VM flavor's package ID uses `.vm` suffix so it can coexist with the standard edition. Keep this explicit while deciding long-term package/update strategy; do not silently change package ID or signing identity.

## Baseline test status

- Android VM APK CI build and packaging: PASS on commit `e5f4528...`.
- Android unit/instrumentation tests: NOT PRESENT in the reviewed source tree; not run.
- x86_64 PC OS QEMU boot + GRUB ISO QEMU boot: PASS on related commit `28110a3...`.
- ARM64 PC OS QEMU boot to BusyBox login: PASS on related commit `28110a3...`.
- Physical tablet installation, QEMU native library loading on the tablet, guest boot/display/input, disk persistence, thermal behaviour and app lifecycle: NOT TESTED.
- Physical laptop/desktop boot: NOT TESTED.

## Safe-to-preserve work

Preserve the existing Android desktop shell and download improvements; the QubeVM pin, checksum validation, native library packaging, VM manager integration, app-private storage direction, KVM detection and GPL notices; the x86_64 Buildroot/GRUB boot path; and the ARM64 Buildroot guest bring-up path. Extend these incrementally rather than replacing the project.

## Baseline decision

Use the reviewed PR head as the starting point, but do not merge PR #1. Continue on the existing isolated branch `bekroid/unified-one-apk-implementation` only after confirming it points at the reviewed commit. First engineering priority is to make a persistent ARM64 guest disk and prove its boot, then package that guest and manifest into the same APK with safe extraction. The x86_64 PC ISO remains a separate output built from the same PC OS source for future physical PCs.
