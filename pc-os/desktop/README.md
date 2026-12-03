# Bekroid PC OS desktop

This folder defines the graphical desktop milestone for the Linux ARM64 guest.

## Desktop direction

- Display system: Wayland.
- Compositor: Weston, initially using the QEMU virtual display path.
- Bekroid shell: a lightweight Qt/QML desktop shell, started automatically after the graphical session is stable.
- Visual identity: deep navy background, Bekroid blue accents, a simple Bekroid mark, clear app icons and a bottom taskbar.
- First built-in apps: Bek Files, Bek Settings, Bek Terminal, Bek Notes and a system information panel.

## Build sequence

1. Keep the ARM64 kernel + initramfs serial boot test green.
2. Add and verify the Wayland/Weston packages for the Buildroot ARM64 target.
3. Configure QEMU virtual display and confirm the guest can present a graphical session.
4. Add the Bekroid QML shell and start it from the guest session.
5. Add the desktop apps and persistent virtual-disk storage.
6. Connect the Android VM display and touch/mouse input to the guest.

## Honest status

This is the implementation specification, not a claim that the graphical desktop already exists. The current preview is a minimal Linux guest boot. A successful Buildroot/QEMU serial boot proves the Linux base starts; it does not prove graphical output or Android-tablet VM integration. Each stage must be built and tested separately.
