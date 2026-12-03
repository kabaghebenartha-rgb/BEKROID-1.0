# Bekroid Unified Ecosystem Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver one Bekroid Android APK containing Android Mode and a real VM-backed PC Mode, backed by the same PC OS source that builds an x86-64 bootable image for future computers.

**Architecture:** Keep the Kotlin Android desktop shell as the host and QubeVM/QEMU as the embedded ARM64 VM engine. Build the PC OS from one Buildroot project for ARM64 guest use on the tablet and x86-64 boot use on PCs. The APK owns guest setup, image validation, VM lifecycle and the mode-switch experience.

**Tech Stack:** Kotlin, Android SDK 35 / minSdk 30 for the VM APK, QubeVM 7.1.6, QEMU 11.1.3, Buildroot 2026.08.2, Linux, BusyBox; later Weston/Wayland and Qt/QML.

**Spec:** docs/superpowers/specs/2026-12-03-bekroid-unified-ecosystem-design.md

## Global Constraints

- One Bekroid Android APK contains both Android Mode and PC Mode.
- Target tablet: Android 14, ARM64, 8 GB RAM, 128 GB storage.
- VM APK minimum: Android API 30; native host libraries: arm64-v8a.
- QubeVM/QEMU runs as an embedded component; do not launch a second installed VM app.
- ARM64 guest is the first tablet target; x86-64 image is the future PC target.
- VM data and disks remain app-private by default.
- Never expose Android system partitions or physical host disks to the guest.
- Never call a CI build proof of physical-device VM boot.
- Preserve QubeVM GPL-3.0 notices and corresponding-source obligations.
- Keep the working branch isolated from main; do not merge the open draft PR without review.

## Review Focus

- Unsupported QEMU NIC model or machine-specific device mismatch must fail the ARM64 smoke test clearly.
- Missing, truncated or checksum-mismatched guest image must be rejected before VM launch.
- Low free RAM/storage must produce a clear warning and safe refusal, not an app crash.
- Android background/lifecycle transitions must not leave an orphaned VM process or corrupt its disk.
- ARM64 and x86-64 artifacts must never be confused or offered for the wrong target.

---

## Phase 1 — Stabilize the PC OS build foundation

### Task 1: Fix the ARM64 QEMU smoke-test network configuration

**Files:**
- Modify: .github/workflows/build-pc-os.yml
- Test: existing build-arm64 job in the same workflow

**Interfaces:**
- Consumes: Buildroot qemu_aarch64_virt_defconfig outputs Image and rootfs.cpio.
- Produces: a successful ARM64 QEMU serial boot reaching bekroid-pc login:.

- [ ] **Step 1: Record the failing evidence.** The 2026-12-03 run 47081325869 fails with Unsupported NIC model: virtio-net-device at the -nic user,model=virtio-net-device option.
- [ ] **Step 2: Apply the minimal QEMU argument correction.** Replace the shorthand with the explicit pair documented by Buildroot's AArch64 virt example: -netdev user,id=eth0 and -device virtio-net-device,netdev=eth0.
- [ ] **Step 3: Trigger the PC OS workflow on the development branch.**
- [ ] **Step 4: Verify both jobs.** Expected: x86-64 job succeeds; ARM64 job reaches bekroid-pc login:; both artifacts upload.
- [ ] **Step 5: Inspect artifacts.** Confirm x86-64 ISO and ARM64 kernel/rootfs guest bundle exist and record SHA-256 values.
- [ ] **Step 6: Commit the verified workflow correction.**

### Task 2: Make the two PC OS artifacts explicit and reproducible

**Files:**
- Modify: pc-os/README.md
- Modify: .github/workflows/build-pc-os.yml
- Modify: pc-os/grub.cfg only if boot checks identify a real issue

**Interfaces:**
- Consumes: successful x86-64 and ARM64 Buildroot outputs from Task 1.
- Produces: clearly named, architecture-labelled artifacts and checksums.

- [ ] **Step 1: Verify artifact contents and architecture using file and image metadata in CI.**
- [ ] **Step 2: Add checksum generation and upload checksums beside each artifact.**
- [ ] **Step 3: Ensure the ARM64 guest bundle includes the kernel and a root filesystem suitable for QEMU boot; document exact QEMU machine/CPU/console arguments.**
- [ ] **Step 4: Re-run both QEMU boot checks and inspect the artifact list.**
- [ ] **Step 5: Commit only after both architectures pass.**

## Phase 2 — Turn the embedded VM into Bekroid PC Mode

### Task 3: Define a reproducible Bekroid ARM64 guest image setup

**Files:**
- Create or modify: pc-os/ guest image configuration and documentation
- Modify: vm/ENGINE_EVALUATION.md
- Test: Buildroot ARM64 QEMU boot workflow

**Interfaces:**
- Consumes: ARM64 Buildroot image from Task 2 and QubeVM 7.1.6 embedded manager.
- Produces: a versioned ARM64 guest image with checksum, compatible boot method and documented resource minimums.

- [ ] **Step 1: Inspect the pinned QubeVM guest-creation and boot APIs in the exact pinned source revision.** Confirmed: MachineController.createVM(String) is package-private; Machine.setArch(Config.Arch) is public; machine type, CPU, CPU count, RAM, kernel, initrd, boot arguments and graphics setters are package-private; QubeActivity.startVM() is public. The pinned ARM64 lists include machine type virt and CPU cortex-a53.
- [ ] **Step 2: Choose the supported kernel/initrd boot path.** QubeVM's Machine model has kernel, initrd and append fields, matching the current Buildroot Image + rootfs.cpio output. Use a package-local adapter only if needed to call the package-private provisioning APIs.
- [ ] **Step 3: Build a small ARM64 guest image and boot it in QEMU using the same machine type and device configuration intended for the app.**
- [ ] **Step 4: Record image version, SHA-256, size, guest architecture and boot arguments.**
- [ ] **Step 5: Commit the image contract and reproducible build configuration.**

### Task 4: Add a real Android Mode / PC Mode switch in the single APK

**Files:**
- Modify: app/src/main/java/com/bekroid/android/MainActivity.kt
- Modify: app/src/vm/java/com/bekroid/android/vm/BekVmActivity.java
- Create: app/src/vm/java/com/max2idea/android/qube/machine/BekroidGuestProvisioner.java if package-local access is required by the pinned QubeVM API
- Modify: app/src/vm/AndroidManifest.xml
- Modify: app/build.gradle.kts only if packaging or versioning requires it
- Create: focused Android tests for mode routing and guest provisioning state

**Interfaces:**
- Consumes: versioned guest image contract from Task 3 and embedded QubeVM activity.
- Produces: explicit Android Mode and PC Mode navigation inside the existing Bekroid app; no second app package is required for mode switching.

- [ ] **Step 1: Write tests for mode selection, missing-image state, verified-image state and VM-launch failure state.**
- [ ] **Step 2: Verify the tests fail for the current UI, which only opens the generic QubeVM manager.**
- [ ] **Step 3: Add a PC Mode entry and setup screen within the existing desktop shell.**
- [ ] **Step 4: Add guest-image setup/download with HTTPS validation, checksum verification, free-space checks and app-private storage.**
- [ ] **Step 5: Connect the PC Mode launch action to the supported QubeVM guest-creation API and selected Bekroid image.**
- [ ] **Step 6: Add progress, error, retry, stop and return-to-Android states.**
- [ ] **Step 7: Run Android unit tests and the complete VM APK CI build.**

### Task 5: Complete guest lifecycle and safe resource management

**Files:**
- Modify: VM integration code under app/src/vm/
- Modify: VM-related tests and documentation

**Interfaces:**
- Consumes: PC Mode guest launcher from Task 4.
- Produces: reliable start, pause/resume where supported, shutdown, restart and persisted guest disk/profile state.

- [ ] **Step 1: Add tests for guest lifecycle state transitions and invalid state actions.**
- [ ] **Step 2: Verify tests fail for missing lifecycle handling.**
- [ ] **Step 3: Implement lifecycle handling using QubeVM's supported APIs.**
- [ ] **Step 4: Enforce conservative CPU/RAM defaults and free-space checks; never assume KVM exists.**
- [ ] **Step 5: Add manifest process isolation for BekVmActivity, QubeQGEActivity and MachineService in one dedicated :vm process, or prove an equally safe lifecycle design. This is required because the pinned QubeVM MachineService calls System.exit(0) after the guest exits; that must never kill the Android desktop process.**
- [ ] **Step 6: Review the inherited dataSync foreground-service type against official Android 14 use-case definitions and Play policy. Select and declare the truthful supported type only after evidence; do not assume specialUse is automatically allowed.**
- [ ] **Step 7: Test app pause/resume, process death, rotation, storage persistence and clean shutdown in emulator/CI where possible.**
- [ ] **Step 8: Run the full Android build and tests.**

## Phase 3 — Build the real PC desktop experience

### Task 6: Add the graphical Bekroid PC OS shell

**Files:**
- Modify: Buildroot configuration and packages under pc-os/
- Create: PC OS desktop shell sources and configuration under pc-os/desktop/
- Modify: pc-os/README.md

**Interfaces:**
- Consumes: stable ARM64 and x86-64 boot images.
- Produces: a graphical desktop booting in both architecture builds, with the tablet ARM64 image used by PC Mode.

- [ ] **Step 1: Verify QubeVM's guest display path and the Buildroot QEMU graphics device support.**
- [ ] **Step 2: Add the smallest viable Wayland/Weston graphical target and a boot test that proves the graphical session starts.**
- [ ] **Step 3: Add the Bekroid desktop shell using Qt/QML only after the display path is proven.**
- [ ] **Step 4: Add the first essential PC apps: file manager, settings and terminal.**
- [ ] **Step 5: Build and boot-test both architecture outputs; inspect resource use and image size.**

## Phase 4 — Complete the connected Bekroid ecosystem

### Task 7: Unify downloads, files and app access

**Files:**
- Modify: app/src/main/java/com/bekroid/android/MainActivity.kt or focused Android modules extracted from it
- Modify: PC OS desktop apps/configuration under pc-os/desktop/
- Create: shared behavior/specification tests where platform implementations differ

**Interfaces:**
- Consumes: Android desktop and PC desktop foundations.
- Produces: consistent download/file/app access behavior with platform-appropriate implementations.

- [ ] **Step 1: Inventory existing DownloadManager, WebView, Bek Files and Bek Store behavior against the approved goals.**
- [ ] **Step 2: Add tests for URL validation, file/image/APK/ZIP handling, duplicate names, interrupted downloads and permission-denied states.**
- [ ] **Step 3: Implement only missing behaviors; keep Android system install confirmation and user-granted storage access.**
- [ ] **Step 4: Ensure downloads and file state are discoverable consistently from both modes where technically supported.**
- [ ] **Step 5: Run the Android tests and full build; verify the PC app build.**

### Task 8: Tablet and PC interface quality

**Files:**
- Modify: Android desktop UI and focused view classes
- Modify: PC OS desktop shell and shared design specification

**Interfaces:**
- Consumes: both functional desktop environments.
- Produces: consistent design language, touch and keyboard/mouse behavior, readable tablet layout and accessible controls.

- [ ] **Step 1: Test small-screen and tablet layouts, landscape/portrait, window movement, resize, maximize, minimize and restore.**
- [ ] **Step 2: Add regression tests for layout and window state where possible.**
- [ ] **Step 3: Fix touch target, focus, accessibility label and low-memory issues found by tests.**
- [ ] **Step 4: Verify no decorative control is presented as functional when it has no action.**

## Phase 5 — One complete product acceptance test

### Task 9: Verify the integrated ecosystem end to end

**Files:**
- Modify: QUALITY_AUDIT_2026-12-01.md into a current dated quality report
- Modify: README.md, vm/README.md, pc-os/README.md
- Test: full CI workflows plus one physical tablet acceptance session

**Interfaces:**
- Consumes: all previous tasks.
- Produces: one APK, one x86-64 PC OS image, an ARM64 VM guest image, checksums, test evidence and honest release notes.

- [ ] **Step 1: Run the full Android APK build and all automated tests on the final candidate commit.**
- [ ] **Step 2: Run x86-64 BIOS and UEFI QEMU boot checks and ARM64 guest boot checks.**
- [ ] **Step 3: Install the single APK on the Pad Q17 Air running Android 14.**
- [ ] **Step 4: Test one joined user journey: Android Mode → PC Mode setup → guest boot → display/input → files/storage/network → shutdown → Android Mode → app restart and persistence.**
- [ ] **Step 5: Record physical device model, Android version, RAM/storage observations, KVM status, performance, thermal behavior and every failure.**
- [ ] **Step 6: Fix defects and repeat the complete relevant journey.**
- [ ] **Step 7: Publish artifacts only with exact checksums and label each feature by its highest verified gate.**

## Deferred scope

A broad catalogue of PC software, Windows compatibility, a general-purpose app store, hardware-driver coverage across all PCs, and high-performance x86 emulation on the tablet are not release claims for the first integrated milestone. They require later, separately scoped work.
