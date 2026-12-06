# Bekroid Windows + Android Architecture Integration

Status: architecture baseline and implementation plan  
Target: one Bekroid Android application containing Android Mode and PC Mode  
Android host baseline: Android 11+ (API 30+), ARM64  
PC guest baseline: ARM64 Linux Bekroid PC OS

## Product rule

Bekroid is one product with two execution environments:

- **Android Mode** is the native Android application and desktop shell.
- **PC Mode** is the real Bekroid Linux PC OS running in the integrated virtual machine.
- Both modes share a Bekroid identity, launcher concepts, user-facing file workflows, settings vocabulary, and application catalogue where the platform boundaries permit it.
- PC Mode must not be a disconnected companion APK. The PC guest remains bundled and launched by the same Android application.
- The desktop may use familiar Windows interaction patterns, but it is not Microsoft Windows and does not claim Windows binary compatibility.

## Research principles adopted

### From modern Windows

1. Separate user applications from privileged operating-system services.
2. Keep each application/process isolated; a crash in one ordinary app should not take down the shell or kernel.
3. Use a central window-composition layer to manage z-order, focus, minimize, maximize, restore, and window geometry.
4. Keep system services responsible for cross-cutting functions such as storage, networking, device discovery, power, and updates.
5. Treat accessibility, keyboard navigation, pointer input, and multi-window workflows as core desktop behaviour.

References:
- Microsoft Learn, [User mode and kernel mode](https://learn.microsoft.com/en-us/windows-hardware/drivers/gettingstarted/user-mode-and-kernel-mode)
- Microsoft Learn, [Kernel-mode driver architecture](https://learn.microsoft.com/en-us/windows-hardware/drivers/kernel/)
- Microsoft Learn, [Desktops](https://learn.microsoft.com/en-us/windows/desktop/winstation/desktops)

### From modern Android

1. Respect the Android Activity and process lifecycle; the OS can reclaim background processes.
2. Use Android's permission model and least-privilege storage access. Do not request broad access when the Storage Access Framework is sufficient.
3. Use WorkManager for deferrable persistent work and a correctly declared foreground service only for user-visible work that genuinely needs to continue.
4. Save and restore UI state instead of assuming an Activity or process remains alive.
5. Adapt layouts and input to phones, tablets, keyboards, mice, touch, rotation, and multi-window configurations.
6. Do not assume the app can override Android's system-level process scheduling, memory management, permission prompts, or notification policy.

References:
- Android Developers, [App architecture](https://developer.android.com/topic/architecture/intro)
- Android Developers, [Processes and app lifecycle](https://developer.android.com/guide/components/activities/process-lifecycle)
- Android Developers, [Application fundamentals and sandboxing](https://developer.android.com/guide/components/fundamentals)
- Android Developers, [Tasks and back stack](https://developer.android.com/guide/components/activities/tasks-and-back-stack)
- Android Developers, [Background tasks](https://developer.android.com/develop/background-work/background-tasks)

### From Linux

1. Keep the Linux kernel responsible for CPU scheduling, virtual memory, device drivers, filesystems, networking, and power-management interfaces.
2. Keep desktop applications in user space; use narrow, explicit interfaces to request system operations.
3. Use the guest's actual Linux services and filesystems rather than simulating an operating system in the Android UI.
4. Design for ARM64 and the virtual hardware exposed by the VM. Physical laptop/desktop boot support is a separate hardware compatibility milestone.

References:
- Linux kernel documentation, [Subsystem APIs](https://docs.kernel.org/subsystem-apis.html)
- Linux kernel documentation, [CPU and device power management](https://docs.kernel.org/driver-api/pm/)

## Current repository baseline (reviewed)

The existing Android shell already contains:
- A desktop surface, Start-style launcher, taskbar, and app shortcuts.
- A custom window layer with focus/z-order, drag-to-move, minimize, maximize/restore, and close.
- App windows for built-in Bekroid tools.
- Android system integration for network status, file/folder picking, downloads, and launching installed Android apps.
- A Bek VM screen that checks host ABI, Android API level, memory, CPU count, and KVM accessibility.
- A guest installer that validates the manifest, asset names, sizes and SHA-256 hashes, then installs the guest into app-private storage and preserves the writable guest disk.
- PC Mode launch through the VM Activity using the bundled ARM64 guest.

Important gaps observed in the current baseline:
- Window management is still implemented inside the large MainActivity rather than an independently testable component.
- Existing windows can be dragged, minimized, maximized and closed, but a complete resize interaction and robust configuration-change restoration are not yet established.
- The shell's in-memory window list is not yet a durable desktop session model.
- Android apps are launched through Android intents; they are not converted into Linux guest applications.
- The Android and guest filesystems are separate. Shared-file workflows need an explicit, permission-aware bridge; never expose Android private storage or raw system partitions to the guest.
- The current PC guest boot test does not prove performance or successful operation on every physical tablet.
- A Linux console boot is not yet a finished graphical PC desktop.

## Target architecture

```text
Bekroid Android APK
|
+-- Android Mode
|   +-- Desktop shell (launcher, taskbar, notification centre)
|   +-- Window manager (focus, z-order, move, resize, snap, minimize, restore)
|   +-- App catalogue and Android app-intent adapter
|   +-- Bekroid settings and permission explanations
|   +-- File bridge (Storage Access Framework, explicit user grants)
|   +-- Lifecycle-aware work coordinator
|
+-- Bekroid Core contracts
|   +-- App descriptor and launch request
|   +-- User-visible notification/event model
|   +-- Shared file import/export contract
|   +-- Session and preference schema
|
+-- PC Mode
    +-- VM controller and lifecycle
    +-- ARM64 Bekroid Linux guest
        +-- Linux kernel
        +-- init and guest services
        +-- guest desktop/window manager
        +-- Linux applications and files
```

The Core contracts are data formats and interfaces, not a shared kernel. Android remains governed by Android; the PC guest remains governed by its Linux kernel.

## Integration work sequence

### Phase 1 — Desktop foundation
- Extract window state and operations from MainActivity into a small WindowManager/controller.
- Add safe resize handles and minimum/maximum window bounds.
- Persist only serializable window/session metadata; recreate app content through each app's factory.
- Restore focus and taskbar state after Activity recreation.
- Support touch, mouse, keyboard, back navigation, and tablet/phone sizing.
- Add automated tests for window geometry, focus, minimize/restore, close, and session restoration.

### Phase 2 — Android behaviour
- Add a Bekroid notification centre that reflects notifications generated by Bekroid itself. Android notification access remains controlled by Android.
- Add a permissions dashboard that explains and deep-links to Android permission settings; it must not pretend to grant permissions itself.
- Use WorkManager for resumable/deferred maintenance tasks. Use a foreground service only for user-visible, ongoing VM work if Android policy and the VM engine require it.
- React safely to pause, stop, configuration change, low-memory callbacks, and process recreation.
- Keep Android app launches delegated to Android intents and the package visibility rules.

### Phase 3 — PC desktop foundation
- Build a real graphical desktop in the Linux guest: compositor/window manager, panel/taskbar, app launcher, file manager, settings, terminal, and session manager.
- Keep the guest applications and services isolated from the Android host.
- Add guest-side process and memory monitoring using Linux facilities.
- Add VM pause/resume/shutdown handling and clear user-visible VM state.
- Avoid claiming hardware acceleration unless it is detected and verified.

### Phase 4 — Shared experience
- Define a versioned shared file-transfer protocol.
- Start with explicit import/export through Android's Storage Access Framework and a guest-visible exchange directory.
- Add shared clipboard only after a safe, permission-aware bridge is implemented.
- Use one app catalogue that can show Android apps and PC guest apps as distinct app types, with the correct launcher for each.
- Preserve separate security boundaries and storage ownership.

### Phase 5 — Reliability and device validation
- Unit-test the Android shell and guest control logic.
- Run guest boot tests in CI and validate image checksums and provenance.
- Test installation, launch, suspend/resume, disk persistence, and graceful shutdown on the target tablet.
- Measure CPU, memory, temperature, storage use, battery drain, and frame responsiveness.
- Keep a reduced-resource mode for devices with limited RAM and no KVM.
- Only after the Android VM experience is stable, continue the separate direct-boot PC image work for compatible laptops/desktops.

## Non-negotiable safety and quality rules

- Never root the Android device or modify its boot/system partitions for normal Bekroid operation.
- Never expose raw Android disks or privileged host paths to the guest.
- Never silently install Android applications or bypass Android permission dialogs.
- Do not keep a VM running invisibly in the background; show its state and provide pause/shutdown controls.
- Do not consume all available host RAM/CPU. Start with conservative guest limits and adapt only after device measurements.
- Keep the user's writable guest disk safe across app updates; use verified, atomic image installation.
- A CI QEMU boot is not a physical-device test. Report these separately.
- Do not describe a planned feature as implemented until code, automated tests, and relevant device tests support that claim.

## Acceptance criteria

A milestone is complete only when:
1. The same APK contains Android Mode and PC Mode.
2. Android Mode remains usable when PC Mode is stopped or fails.
3. PC Mode boots the actual bundled ARM64 Linux guest in the VM.
4. Android and guest storage remain isolated unless the user explicitly transfers a file.
5. Window state and user data survive normal app recreation and updates.
6. Tests cover success, failure, low-memory, low-storage, permission-denied, and interrupted-install paths.
7. The physical tablet test report is kept separate from CI results.
