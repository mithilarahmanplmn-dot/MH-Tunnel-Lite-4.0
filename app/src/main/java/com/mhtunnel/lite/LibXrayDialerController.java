
package com.mhtunnel.lite;

import android.net.VpnService;
import android.util.Log;

import libXray.DialerController;

public final class LibXrayDialerController
        implements DialerController {

    private static final String TAG =
            "LibXrayDialer";

    private final VpnService vpnService;

    public LibXrayDialerController(
            VpnService vpnService
    ) {
        if (vpnService == null) {
            throw new IllegalArgumentException(
                    "VpnService is required"
            );
        }

        this.vpnService = vpnService;
    }

    @Override
    public boolean protectFd(long fd) {

        if (fd <= 0) {
            Log.e(TAG, "Invalid file descriptor");
            return false;
        }

        try {
            boolean protectedFd =
                    vpnService.protect((int) fd);

            if (!protectedFd) {
                Log.e(TAG,
                        "Socket protection failed");
            }

            return protectedFd;

        } catch (Exception error) {

            Log.e(TAG,
                    "Unable to protect socket",
                    error);

            return false;
        }
    }
}
