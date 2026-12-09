package com.mhtunnel.lite;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Build;

/**
 * Creates the persistent notification used by the VPN foreground service.
 * The service remains responsible for calling startForeground() and stopForeground().
 */
public final class VpnNotificationHelper {
    public static final String CHANNEL_ID = "mh_tunnel_vpn_status";
    public static final int DEFAULT_NOTIFICATION_ID = 4104;

    private VpnNotificationHelper() {
    }

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "MH Tunnel VPN",
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("VPN connection status and controls");
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
    }

    /**
     * Build a notification. Supply an Activity PendingIntent to open the app.
     * stopActionIntent may be null; when provided, it should target a safe,
     * explicit app component that asks the VPN service to stop.
     */
    public static Notification build(
            Context context,
            String title,
            String message,
            PendingIntent openAppIntent,
            PendingIntent stopActionIntent,
            boolean ongoing) {
        createChannel(context);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(context);
            builder.setPriority(Notification.PRIORITY_LOW);
        }

        builder.setContentTitle(title == null ? "MH Tunnel Lite" : title)
                .setContentText(message == null ? "VPN service active" : message)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setOngoing(ongoing)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE);

        if (openAppIntent != null) {
            builder.setContentIntent(openAppIntent);
        }
        if (stopActionIntent != null) {
            builder.addAction(
                    android.R.drawable.ic_media_pause,
                    "Stop VPN",
                    stopActionIntent);
        }
        return builder.build();
    }
}
