
package com.mhtunnel.lite;

import android.net.VpnService;
import android.util.Log;

import libXray.LibXray;

public final class LibXrayControllerManager {

    private static final String TAG =
            "LibXrayControllerManager";

    private final VpnService vpnService;

    private LibXrayDialerController dialerController;

    private boolean registered = false;

    public LibXrayControllerManager(
            VpnService vpnService
    ) {
        if (vpnService == null) {
            throw new IllegalArgumentException(
                    "VpnService is required"
            );
        }

        this.vpnService = vpnService;
    }

    public synchronized void register()
            throws Exception {

        if (registered) {
            return;
        }

        LibXrayDialerController controller =
                new LibXrayDialerController(vpnService);

        LibXray.registerDialerController(controller);

        dialerController = controller;
        registered = true;

        Log.i(TAG, "Dialer controller registered");
    }

    public synchronized void unregister() {

        if (!registered) {
            return;
        }

        try {
            LibXray.registerDialerController(null);

            Log.i(TAG,
                    "Dialer controller unregistered");

        } catch (Exception error) {

            Log.e(TAG,
                    "Controller unregister failed",
                    error);

        } finally {

            dialerController = null;
            registered = false;
        }
    }

    public synchronized boolean isRegistered() {
        return registered;
    }
}
