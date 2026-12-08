package com.mhtunnel.lite;

import android.net.VpnService;
import android.content.Intent;
import android.os.IBinder;

public class MhTunnelVpnService extends VpnService {

    public static final String ACTION_STOP =
            "com.mhtunnel.lite.ACTION_STOP_VPN";

    @Override
    public IBinder onBind(Intent intent) {
        return super.onBind(intent);
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId
    ) {

        if (intent != null &&
                ACTION_STOP.equals(intent.getAction())) {

            stopSelf();
            return START_NOT_STICKY;
        }

        // Tunnel engine is not implemented yet.
        // Never report a fake VPN connection.

        stopSelf();
        return START_NOT_STICKY;
    }

    @Override
    public void onRevoke() {
        stopSelf();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }
}
