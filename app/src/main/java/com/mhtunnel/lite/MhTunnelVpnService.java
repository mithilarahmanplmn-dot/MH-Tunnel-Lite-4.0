package com.mhtunnel.lite;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

public class MhTunnelVpnService extends VpnService {

    public static final String ACTION_START =
            "com.mhtunnel.lite.ACTION_START_VPN";

    public static final String ACTION_STOP =
            "com.mhtunnel.lite.ACTION_STOP_VPN";

    private static final String TAG = "MHTunnelVPN";
    private static final String CHANNEL_ID = "mh_vpn_channel";
    private static final int NOTIFICATION_ID = 4001;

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
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        String action = intent.getAction();

        if (ACTION_STOP.equals(action)) {
            stopVpnService();
            return START_NOT_STICKY;
        }

        if (ACTION_START.equals(action)) {
            startVpnService();
            return START_NOT_STICKY;
        }

        stopSelf(startId);
        return START_NOT_STICKY;
    }

    private void startVpnService() {
        createNotificationChannel();

        Notification notification = buildNotification();

        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
                );
            } else {
                startForeground(
                        NOTIFICATION_ID,
                        notification
                );
            }

            Log.i(TAG,
                    "Foreground service started. Tunnel is NOT connected.");

        } catch (RuntimeException error) {
            Log.e(TAG,
                    "Could not start foreground VPN service",
                    error);

            stopForeground(true);
            stopSelf();
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "MH Tunnel VPN",
                            NotificationManager.IMPORTANCE_LOW
                    );

            channel.setDescription(
                    "MH Tunnel Lite VPN service status"
            );

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent stopIntent = new Intent(this, MhTunnelVpnService.class);
        stopIntent.setAction(ACTION_STOP);

        PendingIntent stopPendingIntent =
                PendingIntent.getService(
                        this,
                        4002,
                        stopIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        Notification.Builder builder;

        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        return builder
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("MH Tunnel Lite")
                .setContentText("Tunnel engine not connected")
                .setStyle(new Notification.BigTextStyle()
                        .bigText("VPN service is running, but no tunnel connection is active."))
                .setOngoing(true)
                .addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        "Stop",
                        stopPendingIntent
                )
                .build();
    }

    private void stopVpnService() {
        stopForeground(true);
        Log.i(TAG, "VPN foreground service stopped.");
        stopSelf();
    }

    @Override
    public void onRevoke() {
        stopVpnService();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        stopForeground(true);
        super.onDestroy();
    }
}
