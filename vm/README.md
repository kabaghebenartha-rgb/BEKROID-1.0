# Bek VM — Architecture and Development Status

Bek VM is the virtual-machine component of the unified Bekroid project. Its purpose is to create and manage guest computers and, eventually, run Bekroid PC OS from an ISO or disk image inside Bekroid Android.

## Intended user experience

- Create a virtual machine profile.
- Choose a supported guest architecture and machine type.
- Select an ISO or bootable disk image using Android's Storage Access Framework.
- Configure virtual CPU count, RAM and virtual disk size within safe device limits.
- Start, pause, resume and shut down a guest.
- Keep each guest's virtual disk and settings in its own app-private directory.
- Show clear compatibility, memory and storage warnings before starting.

## Engine strategy

QEMU is the reference system-emulation engine. It models a complete machine and can boot a guest operating system; its virtual disk formats and snapshot capabilities are documented upstream.

- Official QEMU overview: https://www.qemu.org/docs/master/about/
- System emulation guide: https://www.qemu.org/docs/master/system/
- Disk image and snapshot guide: https://www.qemu.org/docs/master/system/images.html

The PC OS pipeline now has two guest targets: an x86_64 ISO for conventional PC virtual machines and an ARM64 kernel/initramfs bundle for ARM64 VM experiments. On the user's ARM64 Android tablet, an ARM64 guest is the more appropriate first architecture to test; an x86_64 guest would require cross-architecture emulation and may be slow. An Android VM engine still requires a separately built and maintained Android-compatible native backend, Android NDK integration, lifecycle handling, storage permissions, and device testing. The desktop QEMU binary cannot simply be copied into an APK.

## Android constraints

- Full x86_64 emulation on an ARM phone can be slow.
- Hardware acceleration is device- and OS-dependent; it must be detected, not assumed.
- RAM and battery use must be bounded.
- VM storage must be isolated in app-private storage by default.
- Guest networking must be explicitly configured and safely isolated.
- A selected ISO is only boot media; selecting it does not mean it has booted.

## Security requirements

- Never expose host physical disks or Android system partitions to a guest.
- Never mount arbitrary host paths into a guest by default.
- Validate selected image size and available storage before copying or launching.
- Use read-only boot media where possible and separate writable virtual disks.
- Provide force-stop and clean shutdown handling.
- Make VM engine licensing and notices available in the app.

## Current status

**Profile manager foundation implemented in Bekroid Android.** The app now has a Bek VM entry in the desktop, Start menu and App Library. It can save a local VM profile (name, virtual CPU count and guest RAM choice) and select a boot-image file through Android's document picker. Its host-readiness panel reports the Android 10+ app baseline, candidate engine API requirement, 64-bit ABI, CPU count, RAM and whether `/dev/kvm` is accessible. The selected image is retained as a URI reference; it is not copied, mounted or executed.

**Not implemented yet:** Android QEMU/native backend, virtual disk creation, guest networking, pause/resume/shutdown service, and working ISO boot. The Start control is deliberately disabled so the profile screen cannot imply that an engine exists. The next phase is to get both desktop QEMU smoke tests passing, prioritize the ARM64 guest for the Android tablet, then evaluate a maintained Android-compatible QEMU port before integrating a native engine into the APK.
