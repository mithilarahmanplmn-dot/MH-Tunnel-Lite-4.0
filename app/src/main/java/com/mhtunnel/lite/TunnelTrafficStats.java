package com.mhtunnel.lite;

import android.os.SystemClock;

/**
 * Thread-safe traffic counter for bytes actually processed by the tunnel.
 *
 * The VPN engine must call addReceivedBytes/addSentBytes at its real packet
 * or transport I/O points. Android device-wide TrafficStats counters are
 * intentionally not used because they would report unrelated app traffic.
 */
public final class TunnelTrafficStats {
    public static final class Snapshot {
        public final long receivedBytes;
        public final long sentBytes;
        public final long downloadBytesPerSecond;
        public final long uploadBytesPerSecond;
        public final long elapsedMillis;

        private Snapshot(long receivedBytes, long sentBytes,
                         long downloadRate, long uploadRate, long elapsedMillis) {
            this.receivedBytes = receivedBytes;
            this.sentBytes = sentBytes;
            this.downloadBytesPerSecond = downloadRate;
            this.uploadBytesPerSecond = uploadRate;
            this.elapsedMillis = elapsedMillis;
        }
    }

    private long receivedBytes;
    private long sentBytes;
    private long previousReceived;
    private long previousSent;
    private long previousSampleTime;
    private long startedAt;
    private boolean running;

    public synchronized void start() {
        receivedBytes = 0L;
        sentBytes = 0L;
        previousReceived = 0L;
        previousSent = 0L;
        startedAt = SystemClock.elapsedRealtime();
        previousSampleTime = startedAt;
        running = true;
    }

    public synchronized void addReceivedBytes(long count) {
        if (running && count > 0) {
            receivedBytes = safeAdd(receivedBytes, count);
        }
    }

    public synchronized void addSentBytes(long count) {
        if (running && count > 0) {
            sentBytes = safeAdd(sentBytes, count);
        }
    }

    public synchronized Snapshot snapshot() {
        long now = SystemClock.elapsedRealtime();
        long interval = Math.max(1L, now - previousSampleTime);
        long downDelta = Math.max(0L, receivedBytes - previousReceived);
        long upDelta = Math.max(0L, sentBytes - previousSent);

        long downRate = (downDelta * 1000L) / interval;
        long upRate = (upDelta * 1000L) / interval;

        previousReceived = receivedBytes;
        previousSent = sentBytes;
        previousSampleTime = now;

        long elapsed = running ? Math.max(0L, now - startedAt) : 0L;
        return new Snapshot(receivedBytes, sentBytes, downRate, upRate, elapsed);
    }

    public synchronized void stop() {
        running = false;
    }

    public synchronized void reset() {
        running = false;
        receivedBytes = 0L;
        sentBytes = 0L;
        previousReceived = 0L;
        previousSent = 0L;
        previousSampleTime = 0L;
        startedAt = 0L;
    }

    private static long safeAdd(long current, long increment) {
        if (Long.MAX_VALUE - current < increment) {
            return Long.MAX_VALUE;
        }
        return current + increment;
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0) {
            bytes = 0;
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double value = bytes;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unit = 0;
        while (value >= 1024.0 && unit < units.length - 1) {
            value /= 1024.0;
            unit++;
        }
        return String.format(java.util.Locale.US, "%.2f %s", value, units[unit]);
    }

    public static String formatSpeed(long bytesPerSecond) {
        return formatBytes(bytesPerSecond) + "/s";
    }
}
