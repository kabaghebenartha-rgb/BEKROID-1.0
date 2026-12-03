package com.max2idea.android.qube.machine;

import com.max2idea.android.qube.main.Config;

import java.io.File;

/**
 * Applies the known-safe first-boot settings for the bundled Bekroid ARM64 guest.
 * Kept in QubeVM's package so it can use the library's package-private setters.
 */
public final class BekroidGuestProfile {
    private BekroidGuestProfile() {
    }

    public static void configure(Machine machine, String kernelPath, String diskPath) {
        if (machine == null) {
            throw new IllegalArgumentException("No Bekroid VM profile is selected.");
        }
        File kernel = new File(kernelPath == null ? "" : kernelPath);
        File disk = new File(diskPath == null ? "" : diskPath);
        if (!kernel.isFile() || !kernel.canRead()) {
            throw new IllegalArgumentException("The bundled Bekroid PC OS kernel is missing or unreadable.");
        }
        if (!disk.isFile() || !disk.canRead() || !disk.canWrite()) {
            throw new IllegalArgumentException("The Bekroid PC OS writable disk is missing or inaccessible.");
        }

        machine.setArch(Config.Arch.aarch64);
        machine.resetBoardDefaultsForArchChange();
        machine.setCpuNum(1);
        machine.setMemory(512);
        machine.setKernel(kernel.getAbsolutePath());
        machine.setHdaImagePath(disk.getAbsolutePath());
        machine.setAppend("root=/dev/vda rw rootwait console=ttyAMA0,115200");
    }
}
