package com.mhtunnel.lite;

import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;

public final class VpnConnectionManager {

    private VpnConnectionManager() {
        // Utility class.
    }

    public static boolean hasVpnPermission(Context context) {
        return VpnService.prepare(context) == null;
    }

    public static void start(Context context) {
        if (!hasVpnPermission(context)) {
            throw new IllegalStateException(
                    "VPN permission is required before starting."
            );
        }

        Intent intent = new Intent(
                context,
                MhTunnelVpnService.class
        );

        intent.setAction(MhTunnelVpnService.ACTION_START);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        Intent intent = new Intent(
                context,
                MhTunnelVpnService.class
        );

        intent.setAction(MhTunnelVpnService.ACTION_STOP);
        context.startService(intent);
    }
}

