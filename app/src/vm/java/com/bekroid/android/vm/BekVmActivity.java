package com.bekroid.android.vm;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.max2idea.android.qube.log.Logger;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.machine.BekroidGuestProfile;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.MachineAction;
import com.max2idea.android.qube.machine.MachineController;

import java.io.File;
import java.util.ArrayList;

/**
 * Bekroid's in-app QEMU manager activity.
 *
 * The optional VM edition bundles the ARM64-host QubeVM libraries and the
 * verified ARM64 Bekroid PC OS guest. PC Mode uses a persistent app-private
 * root disk and configures the guest profile before starting QEMU.
 */
public final class BekVmActivity extends QubeActivity {
    public static final String EXTRA_GUEST_MODE = "com.bekroid.android.vm.BEKROID_GUEST_MODE";
    public static final String EXTRA_PROFILE_NAME = "com.bekroid.android.vm.GUEST_PROFILE_NAME";
    public static final String EXTRA_KERNEL_PATH = "com.bekroid.android.vm.GUEST_KERNEL_PATH";
    public static final String EXTRA_DISK_PATH = "com.bekroid.android.vm.GUEST_DISK_PATH";
    public static final String EXTRA_SOURCE_COMMIT = "com.bekroid.android.vm.GUEST_SOURCE_COMMIT";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean guestStartHandled;
    private int configureAttempts;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        QubeApplication.arch = Config.Arch.aarch64;
        Config.clientClass = getClass();
        QubeApplication.applyArchQuirks();

        // Stock Android devices often do not expose /dev/kvm to apps.
        // Only enable KVM when the device node is actually accessible.
        File kvmDevice = new File("/dev/kvm");
        Config.enableKVM = kvmDevice.exists()
                && kvmDevice.canRead()
                && kvmDevice.canWrite();

        super.onCreate(savedInstanceState);
        Logger.setupLogFile("/bekroid-vm-log.txt");

        if (isBekroidGuestMode()) {
            // Allow QubeActivity to finish setting up its controller and listeners.
            mainHandler.postDelayed(this::selectOrCreateBekroidProfile, 600);
        }
    }

    private String getBekroidProfileName() {
        String requested = getIntent().getStringExtra(EXTRA_PROFILE_NAME);
        if (requested == null) {
            return "Bekroid PC";
        }
        String safeName = requested.replaceAll("[^A-Za-z0-9 _-]", "_").trim();
        if (safeName.length() > 32) {
            safeName = safeName.substring(0, 32).trim();
        }
        return safeName.isEmpty() ? "Bekroid PC" : safeName;
    }

    private boolean isBekroidGuestMode() {
        return getIntent() != null && getIntent().getBooleanExtra(EXTRA_GUEST_MODE, false);
    }

    private void selectOrCreateBekroidProfile() {
        if (!isBekroidGuestMode() || MachineController.getInstance().isRunning()) {
            return;
        }

        String profileName = getBekroidProfileName();
        ArrayList<String> storedMachines = MachineController.getInstance().getStoredMachines();
        if (storedMachines.contains(profileName)) {
            notifyAction(MachineAction.LOAD_VM, profileName);
        } else {
            notifyAction(MachineAction.CREATE_VM, profileName);
        }
    }

    @Override
    public void onEvent(Machine machine, MachineController.Event event, Object value) {
        super.onEvent(machine, event, value);
        if (!isBekroidGuestMode() || guestStartHandled) {
            return;
        }
        if (event == MachineController.Event.MachineCreated ||
                event == MachineController.Event.MachineLoaded) {
            mainHandler.postDelayed(this::configureAndStartBekroidGuest, 900);
        }
    }

    private void configureAndStartBekroidGuest() {
        if (guestStartHandled || !isBekroidGuestMode()) {
            return;
        }

        Machine machine = MachineController.getInstance().getMachine();
        if (machine == null) {
            if (configureAttempts++ < 5) {
                mainHandler.postDelayed(this::configureAndStartBekroidGuest, 500);
            } else {
                Toast.makeText(this, "Bekroid could not load its PC OS profile.", Toast.LENGTH_LONG).show();
            }
            return;
        }

        String kernelPath = getIntent().getStringExtra(EXTRA_KERNEL_PATH);
        String diskPath = getIntent().getStringExtra(EXTRA_DISK_PATH);
        try {
            BekroidGuestProfile.configure(machine, kernelPath, diskPath);
            guestStartHandled = true;
            Toast.makeText(this, "Starting the Bekroid ARM64 PC OS guest…", Toast.LENGTH_SHORT).show();
            startBekroidGuest();
        } catch (Exception error) {
            Toast.makeText(
                    this,
                    "Bekroid PC Mode could not configure its guest: " + error.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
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
