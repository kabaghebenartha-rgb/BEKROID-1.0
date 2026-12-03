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
- Task 1 verification: awaiting Android CI run on the isolated branch (latest run at start of ledger: 47163775606).
