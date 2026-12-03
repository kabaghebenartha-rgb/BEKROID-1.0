# Bekroid One-APK, Two-Mode Ecosystem Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver one Bekroid Android APK that contains the Android desktop and a built-in PC Mode that boots the real Bekroid ARM64 PC OS guest, while also producing an x86_64 bootable PC OS image for future laptops/desktops.

**Architecture:** Keep the existing BEKROID-1.0 repository and review the current draft PR before merging. The Android APK bundles the Bekroid desktop, QubeVM/QEMU ARM64 host engine and a compressed ARM64 PC OS guest image; PC Mode extracts the guest into app-private storage and boots it with persistent virtual storage. Build the same PC OS source as an x86_64 bootable image for compatible PCs.

**Tech Stack:** Kotlin/Java Android app, Gradle, Android SDK 35, QubeVM/QEMU 11.1.3 (pinned source and native package), Android NDK native libraries, Buildroot 2026.08.2, Linux ARM64 and x86_64, GRUB2, GitHub Actions, QEMU system emulation.

**Spec:** `documentation/BEKROID_UNIFIED_APK_ARCHITECTURE.md`

## Global Constraints

- One tablet installation: one APK, one Bekroid application, Android Mode and PC Mode together.
- Primary device target: Android 14 on ARM64; VM-enabled APK minSdk remains API 30 unless a separately researched engine supports lower.
- Keep the existing BEKROID-1.0 repository as the source of truth; preserve existing working features and review PR #1 before merging.
- Do not overwrite main or merge the draft PR blindly.
- Keep VM disks and extracted guest images in app-private storage; use SAF for user-selected files.
- Do not expose Android system partitions or physical host disks to the guest.
- KVM is optional and must be detected; TCG is the safe default on stock Android.
- Preserve QubeVM/QEMU license notices and corresponding-source obligations.
- Keep stable APK signing identity; never ask the user to paste signing passwords or private keys into chat.
- A build pass is not a device test. Report each evidence gate accurately.

## Review Focus

- Insufficient free storage during first-run guest extraction: show the required space and stop safely without corrupting files.
- Low available RAM or thermal pressure while the guest is running: apply bounded defaults and provide a safe shutdown path.
- Missing or inaccessible /dev/kvm: fall back to TCG and clearly explain likely performance impact.
- Corrupt or incomplete guest image: verify SHA-256 before extraction and refuse to boot a failed image.
- App interruption, rotation or Android process death during VM use: persist the guest disk/profile and recover to a safe stopped state.

---

### Task 1: Establish a safe baseline from the current development branch

**Files:**
- Review: `.github/workflows/build-apk.yml`
- Review: `.github/workflows/build-pc-os.yml`
- Review: `app/src/main/java/com/bekroid/android/MainActivity.kt`
- Review: `app/src/vm/java/com/bekroid/android/vm/BekVmActivity.java`
- Review: `vm/ENGINE_EVALUATION.md`
- Review: `vm/ANDROID_ENGINE_SPIKE.md`
- Review: `vm/THIRD_PARTY_NOTICES.md`

**Interfaces:**
- Consumes: approved architecture spec and current PR #1 head `c41569006338198b372a240756169018df9604f3`.
- Produces: reviewed baseline report listing safe-to-preserve code, stale documentation, required fixes and exact branch/commit to use for implementation.

- [ ] **Step 1: Compare PR #1 against main** and list all 26 changed files (including the planning documents added during this planning phase), checking package ID, minSdk, signing, native library packaging, storage changes and VM activity registration.
- [ ] **Step 2: Inspect the Android workflow log** and record the exact APK artifact name, package ID, minSdk, signature certificate and SHA-256. Record whether the stable signing step used a persistent key or temporary debug key.
- [ ] **Step 3: Inspect the PC OS workflow logs** and separate the x86_64 result from the ARM64 result. Preserve the x86_64 path that already passed.
- [ ] **Step 4: Run the existing Android build checks** on the chosen isolated implementation branch before changing source. The current repository tree has no dedicated Android unit or instrumentation test source files; record this gap and add behaviour-focused tests before new production behaviour is implemented. QubeVM's current VM service calls `System.exit(0)` after shutdown, so process isolation is a required part of the integration.
- [ ] **Step 5: Create a new isolated implementation branch** from the reviewed development head; do not merge PR #1 until its review and release gates pass. The branch `bekroid/unified-one-apk-implementation` was created from `e5f4528ef30041d334588f8dcb2935876bffb9e5`.

**Acceptance:** No existing work is discarded; baseline commit, build evidence, signing status and known failures are recorded.

### Task 2: Make the ARM64 PC OS guest boot reliably in CI

**Files:**
- Modify: `.github/workflows/build-pc-os.yml`
- Modify: `pc-os/README.md`
- Modify: ARM64 Buildroot configuration under `pc-os/` (create a tracked defconfig if the current inline configuration cannot be reproduced cleanly).
- Create: a guest-image manifest containing architecture, build version, image filenames and SHA-256 values.

**Interfaces:**
- Consumes: Buildroot ARM64 `Image` and root filesystem configuration.
- Produces: a persistent ARM64 guest image and deterministic boot command that can be consumed by the Android APK build.

- [ ] **Step 1: Add a reproducible ARM64 Buildroot configuration** with a writable persistent root filesystem and required virtio block support.
- [ ] **Step 2: Correct the failing QEMU test invocation.** The current failure is `Unsupported NIC model: virtio-net-device`; first prove basic boot without a NIC. The pinned Buildroot 2026.08.2 `qemu_aarch64_virt_defconfig` already selects an ext4 root filesystem. Use `root=/dev/vda rootwait`, `-drive file=.../rootfs.ext4,if=none,format=raw,id=hd0` and `-device virtio-blk-device,drive=hd0` to test a persistent guest disk. Add networking as a separate test with `-netdev user,id=eth0 -device virtio-net-device,netdev=eth0` (not `-nic user,model=virtio-net-device`).
- [ ] **Step 3: Boot-test the ARM64 guest** in QEMU using the same kernel and persistent disk arrangement intended for the Android VM. Require the expected Bekroid login prompt.
- [ ] **Step 4: Package the ARM64 kernel and guest disk** as a compressed artifact and generate a SHA-256 manifest.
- [ ] **Step 5: Keep the x86_64 ISO job green** and boot-test the complete GRUB ISO in QEMU; retain the separate x86_64 image for future PC hardware.
- [ ] **Step 6: Rerun the complete PC OS workflow** and inspect both architecture jobs and uploaded artifacts.

**Acceptance:** x86_64 ISO boot passes; ARM64 guest reaches login in QEMU; both artifacts and checksums are present. No physical-PC claim is made.

### Task 3: Package the Bekroid PC OS guest inside the one Android APK

**Files:**
- Modify: `.github/workflows/build-apk.yml`
- Modify: `app/build.gradle.kts`
- Create: generated APK asset path for the compressed ARM64 guest image and manifest.
- Create: focused Android guest-image installer/validator classes under `app/src/main/java/com/bekroid/android/`.
- Test: Android unit tests for manifest parsing, checksum validation, insufficient storage and safe extraction.

**Interfaces:**
- Consumes: verified ARM64 guest artifact and SHA-256 manifest from Task 2.
- Produces: one APK containing the Android desktop, QEMU engine and Bekroid PC OS guest payload.

- [ ] **Step 1: Add a build dependency** so the Android APK job receives the ARM64 guest artifact from the same source revision.
- [ ] **Step 2: Include the compressed guest payload and manifest** in the APK assets; do not create a second APK or require a separate VM app.
- [ ] **Step 3: Implement first-run extraction** into Bekroid app-private storage with checksum verification, free-space checks, atomic file replacement and recovery after interruption.
- [ ] **Step 4: Add unit tests** for valid image, wrong checksum, missing file, insufficient storage and interrupted extraction.
- [ ] **Step 5: Build and inspect the APK** to confirm that the app shell, ARM64 QEMU libraries, guest payload, package ID and minSdk are all present.

**Acceptance:** One APK artifact contains the Android desktop, VM engine and the default Bekroid ARM64 guest image; extraction is safe and repeatable.

### Task 4: Turn PC Mode into a built-in Bekroid experience

**Files:**
- Modify: `app/src/main/java/com/bekroid/android/MainActivity.kt`
- Modify: `app/src/vm/java/com/bekroid/android/vm/BekVmActivity.java`
- Modify: the QubeVM integration preparation script and VM wrapper as required.
- Create: focused VM profile/launcher and lifecycle classes; avoid expanding `MainActivity.kt` with all VM engine logic.
- Test: Android tests for mode navigation, guest profile creation, storage paths and lifecycle state.

**Interfaces:**
- Consumes: extracted verified ARM64 guest image, VM engine and persisted VM storage.
- Produces: an Android Mode / PC Mode switch and a preconfigured one-tap Bekroid PC OS guest launch.

- [ ] **Step 1: Add Android Mode and PC Mode navigation** to the Bekroid desktop/Start menu; both modes remain inside the same installed app.
- [ ] **Step 2: Create a default Bekroid PC OS guest profile** that points to the packaged ARM64 guest image; users must not need to browse for an ISO to start the built-in PC OS.
- [ ] **Step 3: Implement the QEMU boot configuration** for the persistent guest disk, bounded CPU/RAM, display and safe user-mode networking.
- [ ] **Step 4: Add guest lifecycle controls** for start, clean shutdown, force-stop, restart and return to Android Mode.
- [ ] **Step 5: Connect display and input** for tablet touch, on-screen keyboard and external keyboard/mouse where supported.
- [ ] **Step 6: Add explicit shared-folder access** using a Bekroid-controlled folder; do not mount arbitrary Android host paths.
- [ ] **Step 7: Test app pause/resume, rotation, process recreation and low-memory handling** without corrupting the guest disk.
- [ ] **Step 8: Correctly declare the VM foreground service for Android 14+.** The pinned QubeVM manifest currently labels the long-running VM execution service as `dataSync`, which is intended for data transfer. Evaluate and, if confirmed appropriate, override it as `specialUse`, add `FOREGROUND_SERVICE_SPECIAL_USE` and `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` describing the user-started guest VM use case. Verify the merged manifest and runtime start path. Record Google Play's special-use declaration/review requirement; keep download transfer services separately declared as `dataSync` only when they actually perform data transfer.

**Acceptance:** A user can open Bekroid, choose PC Mode, boot the included Bekroid PC OS guest, interact with it, shut it down and return to Android Mode without installing another app.

### Task 5: Build the graphical Bekroid PC OS experience

**Files:**
- Modify: `pc-os/` Buildroot configuration and overlay.
- Modify: `pc-os/README.md` and `pc-os/desktop/README.md`.
- Create: guest startup scripts, lightweight desktop session and Bekroid shell/app entry points.
- Test: QEMU graphical smoke tests where the CI runner supports the selected display backend.

**Interfaces:**
- Consumes: stable ARM64 and x86_64 Linux boot images from Task 2.
- Produces: the Bekroid PC desktop session and shared app experience for both guest and native PC targets.

- [ ] **Step 1: Keep the text-console boot path as a recovery mode.**
- [ ] **Step 2: Add a lightweight Wayland/Weston graphical session** for the ARM64 guest and validate QEMU virtual display output.
- [ ] **Step 3: Add the Bekroid desktop shell** with taskbar, app launcher, window controls and settings.
- [ ] **Step 4: Add the first built-in apps** (Bek Files, Bek Settings, Bek Terminal and Bek Notes) with real working actions.
- [ ] **Step 5: Port the same PC OS configuration and desktop experience to x86_64** and verify its boot image in BIOS and UEFI QEMU tests.

**Acceptance:** PC Mode boots a graphical Bekroid Linux desktop inside the Android VM; x86_64 PC image boots in QEMU. Features not yet implemented remain labelled as planned.

### Task 6: Stabilize APK signing and safe updates

**Files:**
- Modify: `.github/workflows/build-apk.yml`
- Modify: `app/build.gradle.kts`
- Create: release signing and update documentation without storing secrets in source control.

**Interfaces:**
- Consumes: the approved long-term application package ID and a persistent signing identity stored in GitHub Actions secrets.
- Produces: repeatable APK signing and verifiable update compatibility.

- [ ] **Step 1: Decide and freeze the VM edition package ID** before public release; keep the current side-by-side package strategy during testing so the existing installation is not overwritten.
- [ ] **Step 2: Configure a persistent keystore through GitHub Actions secrets**; never commit the private keystore or share its passwords in chat.
- [ ] **Step 3: Make the workflow fail for release builds** when stable signing secrets are missing; temporary debug signing may be used only for clearly labelled test artifacts.
- [ ] **Step 4: Verify that two consecutive builds use the same signing certificate** and that the second APK can update the first without uninstalling it or deleting app data.

**Acceptance:** The release APK has a persistent signature and a tested in-place update path. Debug artifacts are clearly labelled and never presented as update-safe.

### Task 7: Full Bekroid ecosystem verification and tablet handoff

**Files:**
- Update: `documentation/` architecture, compatibility, release notes and test records.
- Update: GitHub Actions workflows and tests from Tasks 2–6.

**Interfaces:**
- Consumes: Android Mode, PC Mode, ARM64 guest and x86_64 PC image.
- Produces: one integrated release candidate, evidence report and simple tablet testing instructions.

- [ ] **Step 1: Run the complete Android build and automated test suite** on the exact release-candidate commit.
- [ ] **Step 2: Verify the APK** signature, alignment, package metadata, native ABI libraries, bundled guest payload and SHA-256.
- [ ] **Step 3: Run the complete end-to-end journey in an Android emulator/device test environment:** install → Android Mode → PC Mode → guest boot → display/input → file exchange → shutdown → restart → disk persistence → return to Android Mode.
- [ ] **Step 4: Test x86_64 PC OS boot** in both BIOS and UEFI QEMU configurations and inspect the published image.
- [ ] **Step 5: Install on the named Android 14 ARM64 tablet** and repeat the complete user journey; record actual RAM use, storage use, responsiveness and thermal behaviour.
- [ ] **Step 6: Publish a clear status report** separating CI, QEMU, emulator and physical-device evidence, with APK and PC image artifacts and known limitations.

**Acceptance:** One integrated Bekroid APK works through the complete tablet journey; the x86_64 PC image is QEMU-boot verified; physical-device results and remaining risks are documented honestly.

---

## Implementation order

Tasks 1 and 2 establish the safe baseline and guest boot. Task 3 packages the PC OS into the single APK. Task 4 makes PC Mode usable from the Bekroid desktop. Task 5 develops the full graphical PC OS. Tasks 6 and 7 prepare and verify the integrated release.

Do not merge PR #1 or publish a release until the corresponding review and acceptance gates pass.
