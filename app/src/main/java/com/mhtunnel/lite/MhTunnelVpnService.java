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

    public static final String ACTION_STATE =
            "com.mhtunnel.lite.ACTION_VPN_STATE";

    public static final String EXTRA_STATE = "vpn_state";

    public static final String STATE_STOPPED = "STOPPED";
    public static final String STATE_PERMISSION_REQUIRED =
            "PERMISSION_REQUIRED";
    public static final String STATE_READY_NO_ENGINE =
            "READY_NO_TUNNEL_ENGINE";
    public static final String STATE_ERROR = "ERROR";

    private static final String TAG = "MHTunnelVPN";
    private static final String CHANNEL_ID = "mh_vpn_channel";
    private static final int NOTIFICATION_ID = 4001;

    private LibXrayControllerManager controllerManager;

    private NotificationManager notificationManager;

    private boolean foregroundStarted = false;
    private boolean controllerRegistered = false;

    @Override
    public IBinder onBind(Intent intent) {
        return super.onBind(intent);
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId) {

        String action = intent == null
                ? ACTION_START
                : intent.getAction();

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

    private synchronized void startVpnService() {

        if (foregroundStarted) {
            return;
        }

        if (VpnService.prepare(this) != null) {
            sendState(STATE_PERMISSION_REQUIRED);
            stopSelf();
            return;
        }

        try {

            createNotificationChannel();

            Notification notification = buildNotification(
                    "VPN permission granted; engine not connected"
            );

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

            foregroundStarted = true;

            controllerManager =
                    new LibXrayControllerManager(this);

            controllerManager.register();

            controllerRegistered = true;

            /*
             * IMPORTANT:
             * This service does not report VPN connected.
             * The actual Xray TUN transport is not implemented yet.
             */
            sendState(STATE_READY_NO_ENGINE);

            updateNotification(
                    "VPN service ready; Xray engine not connected"
            );

            Log.i(
                    TAG,
                    "VPN service initialized. TUN engine pending."
            );

        } catch (Exception | LinkageError error) {

            Log.e(
                    TAG,
                    "VPN service initialization failed",
                    error
            );

            sendState(STATE_ERROR);

            cleanup();

            stopSelf();
        }
    }

    private void createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= 26) {

            notificationManager =
                    (NotificationManager)
                            getSystemService(NOTIFICATION_SERVICE);

            if (notificationManager != null) {

                NotificationChannel channel =
                        new NotificationChannel(
                                CHANNEL_ID,
                                "MH Tunnel VPN",
                                NotificationManager.IMPORTANCE_LOW
                        );

                channel.setDescription(
                        "MH Tunnel Lite VPN service status"
                );

                notificationManager.createNotificationChannel(
                        channel
                );
            }
        }
    }

    private Notification buildNotification(String message) {

        Intent openIntent =
                new Intent(this, MainActivity.class);

        openIntent.setFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        PendingIntent openPendingIntent =
                PendingIntent.getActivity(
                        this,
                        4003,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        Intent stopIntent =
                new Intent(this, MhTunnelVpnService.class);

        stopIntent.setAction(ACTION_STOP);

        PendingIntent stopPendingIntent =
                PendingIntent.getService(
                        this,
                        4002,
                        stopIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        Notification.Builder builder =
                Build.VERSION.SDK_INT >= 26
                        ? new Notification.Builder(this, CHANNEL_ID)
                        : new Notification.Builder(this);

        return builder
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("MH Tunnel Lite")
                .setContentText(message)
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        "Stop",
                        stopPendingIntent
                )
                .build();
    }

    private void updateNotification(String message) {

        if (notificationManager != null
                && foregroundStarted) {

            notificationManager.notify(
                    NOTIFICATION_ID,
                    buildNotification(message)
            );
        }
    }

    private void sendState(String state) {

        Intent broadcast = new Intent(ACTION_STATE);

        broadcast.setPackage(getPackageName());
        broadcast.putExtra(EXTRA_STATE, state);

        sendBroadcast(broadcast);
    }

    private synchronized void stopVpnService() {

        cleanup();

        sendState(STATE_STOPPED);

        Log.i(TAG, "VPN service stopped.");

        stopSelf();
    }

    private synchronized void cleanup() {

        if (controllerManager != null) {

            try {

                if (controllerRegistered) {
                    controllerManager.unregister();
                }

            } catch (RuntimeException error) {

                Log.e(
                        TAG,
                        "Controller cleanup failed",
                        error
                );

            } finally {

                controllerManager = null;
                controllerRegistered = false;
            }
        }

        if (foregroundStarted) {

            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                //noinspection deprecation
                stopForeground(true);
            }

            foregroundStarted = false;
        }
    }

    @Override
    public void onRevoke() {

        cleanup();

        sendState(STATE_STOPPED);

        super.onRevoke();
    }

    @Override
    public void onDestroy() {

        cleanup();

        super.onDestroy();
    }
}
