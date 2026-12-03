# SDD ledger — plan: docs/superpowers/plans/2026-12-03-bekroid-one-apk-two-modes.md

## Execution environment
- GitHub connector is the available repository interface. A local `git clone` attempt failed because the container could not resolve github.com; no local worktree is available.
- Therefore use an isolated GitHub branch plus GitHub Actions as the build/test workspace. Do not claim local tests were run.
- Isolated branch: `bekroid/unified-one-apk-implementation`.

## Pre-flight interfaces
- Task 2 produces ARM64 kernel + persistent ext4 guest image; Task 3 consumes the same-revision artifact to bundle it in the APK. Interface: `Image`, `rootfs.ext4`, manifest/checksum, build revision. Research confirms Buildroot 2026.08.2's AArch64 QEMU defconfig provides ext4 rootfs; implement this interface explicitly.
- Task 3 produces a single APK with VM engine and packaged guest image; Task 4 consumes extracted image and manifest. Interface: app-private image location, checksum validation, persistent writable guest disk.
- Task 2 also produces x86_64 PC image; Task 5 consumes it for GUI desktop/BIOS/UEFI work.
- Task 4 and Task 6 share Android manifest/service/signing concerns. Service type must be correct before Android 14 release; signing identity must remain stable.

## Task 1: baseline review
- Reviewed PR #1 metadata and all 26 currently changed paths; PR remains draft and unmerged.
- Reviewed Android Gradle configuration, merged manifest source manifests, MainActivity VM entry, VM activity, QubeVM prep script, PC OS workflow, Android workflow, README and VM engineering docs.
- Found no Android unit/instrumentation test source files in current branch.
- Existing Android CI run 47083522095 passed on code commit c41569006338198b372a240756169018df9604f3. APK: 45,462,390 bytes, package com.bekroid.android.vm, minSdk 30, targetSdk 35, SHA-256 445a4adc96bf8c62d4167c866fd22319c26bfa323ee9e78e7f7eaad12a51800a. Uses temporary debug signing certificate; stable secrets absent.
- Existing PC OS run 47081325869: x86_64 job passed; ARM64 kernel/initramfs built, boot test failed because -nic user,model=virtio-net-device is invalid.
- Current Android APK includes QubeVM engine but no Bekroid PC OS guest image; current MainActivity opens QubeVM manager and user selects boot media manually.
- Current ARM64 guest output is kernel + initramfs only; no persistent ext4 guest disk.
- Pinned QubeVM MachineService is declared dataSync though it runs a long-lived VM. Review Android 14 specialUse requirements and override if appropriate.
- Isolated branch created from e5f4528ef30041d334588f8dcb2935876bffb9e5.
- No production source changes or merges made.
- Task 1: complete. Baseline review and safe isolated branch are recorded in `documentation/BEKROID_TASK1_BASELINE_2026-12-03.md`. Baseline Android CI run 47083522095 passed on the unchanged Android source commit; it proves compile/package/signature/alignment only. A newer Android build on the isolated branch and PC OS build were triggered by test/documentation commits and remain supplemental; no physical device test is claimed.

## Task 2: research and implementation readiness
- Research recorded in `documentation/BEKROID_TASK2_RESEARCH_2026-12-03.md`.
- Pinned Buildroot 2026.08.2 AArch64 QEMU defconfig already produces `rootfs.ext4`; the existing workflow additionally creates initramfs and still packages initramfs instead of the writable root disk.
- Correct QEMU ARM64 virt NIC syntax is `-netdev user,id=eth0 -device virtio-net-device,netdev=eth0`; do not pass `virtio-net-device` as the `-nic model`.
- QubeVM `MachineService` uses `System.exit(0)` after guest shutdown. VM runtime components need a private shared process so this does not terminate Bekroid's main desktop.
- Android 14 foreground service audit: current upstream VM service declares `dataSync`; evaluate `specialUse` plus subtype property and Play policy disclosure before release.
- A new persistent ARM64 guest boot test script has appeared on the implementation branch in commit `26d356c64f7c310f5e4565b14fe57ef074f9aa75`; it verifies kernel and ext4 image presence and boots the ext4 image through virtio block. The subsequent workflow invocation is in commit `54b0660602d7fa592e918152a8eb35127548e597`. This is concurrent branch work and has not yet been validated as a passing CI job.
- Task 2 code changes have not yet been made by this execution pass. Await the active CI run on the current branch before replacing the old initramfs/NIC test.

## Task 4 safety fix — isolate the VM runtime process (2026-12-03)

- Created implementation branch `bekroid/vm-process-isolation` from the latest verified one-APK branch head `960d89f26d269848d687f25351ae625d3b953949`; no changes were made to `main` or merged into PR #1.
- Confirmed the pinned QubeVM `MachineService` calls `System.exit(0)` after VM shutdown to unload native QEMU libraries. Running it in the default process would terminate the Bekroid Android desktop too.
- Updated the QubeVM preparation script to put its VM manager screens and service in the dedicated `:bekvm` process. The Bekroid VM activity is assigned to the same process. The main desktop remains in Android's default application process.
- Corrected the upstream foreground-service declaration from `dataSync` to Android's `specialUse` type, with the required permission and subtype property for a user-started VM session. Google Play distribution still needs a policy declaration/review; this code change alone does not grant Play approval.
- Added an APK CI gate that inspects the merged manifest and checks the VM process, service type, permission and subtype property, and rejects the incorrect dataSync permission.
- Verification: CI run 47168553717 was triggered by the workflow update and was in progress at the last check. No successful build or runtime behaviour is claimed until its result is inspected.
- Remaining integration gap: the current APK workflow still does not package the ARM64 PC OS guest image; the separate PC OS workflow must first produce a verified persistent ARM64 kernel/root disk, then the APK pipeline must consume that same-revision artifact and safely install it into app-private storage.
