package com.bekroid.android.vm;

import android.os.Bundle;

import com.max2idea.android.qube.log.Logger;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;

/**
 * Bekroid's in-app QEMU manager activity.
 *
 * The optional VM edition bundles the ARM64-host QubeVM libraries.
 * ARM64 is selected as the first-boot guest architecture because it matches
 * Bekroid's primary Android tablet test target.
 */
public final class BekVmActivity extends QubeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        QubeApplication.arch = Config.Arch.aarch64;
        Config.clientClass = getClass();
        QubeApplication.applyArchQuirks();

        // Stock Android devices often do not expose /dev/kvm to apps.
        // Only enable KVM when the device node is actually accessible.
        java.io.File kvmDevice = new java.io.File("/dev/kvm");
        Config.enableKVM = kvmDevice.exists()
                && kvmDevice.canRead()
                && kvmDevice.canWrite();

        super.onCreate(savedInstanceState);
        Logger.setupLogFile("/qube/bekroid-vm-log.txt");
    }

    @Override
    protected void loadQEMULib() {
        switch (QubeApplication.arch) {
            case x86_64:
                System.loadLibrary("qemu-system-x86_64");
                break;
            case aarch64:
                System.loadLibrary("qemu-system-aarch64");
                break;
            case ppc64:
                System.loadLibrary("qemu-system-ppc64");
                break;
            case sparc:
                System.loadLibrary("qemu-system-sparc");
                break;
            case m68k:
                System.loadLibrary("qemu-system-m68k");
                break;
            case hppa:
                System.loadLibrary("qemu-system-hppa");
                break;
            default:
                throw new IllegalStateException(
                        "This Bekroid VM build does not include the selected guest architecture: "
                                + QubeApplication.arch
                );
        }
    }
}
