package com.mhtunnel.lite;

import android.os.Handler;
import android.os.Looper;

/**
 * Bounded automatic reconnect scheduler.
 *
 * The VPN service/engine must call onDisconnected(false) only after an
 * unexpected disconnect, and provide a callback that starts a real engine.
 */
public final class AutoReconnectController {
    public interface ReconnectCallback {
        void reconnect(int attemptNumber);
    }

    public interface StateListener {
        void onReconnectScheduled(int attemptNumber, long delayMillis);
        void onReconnectStopped(String reason);
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ReconnectCallback callback;
    private final StateListener listener;
    private final int maxAttempts;
    private final long initialDelayMillis;
    private final long maxDelayMillis;

    private boolean enabled;
    private boolean userStopped = true;
    private int attempts;
    private Runnable pending;

    public AutoReconnectController(
            ReconnectCallback callback,
            StateListener listener,
            int maxAttempts,
            long initialDelayMillis,
            long maxDelayMillis) {
        if (callback == null) {
            throw new IllegalArgumentException("Reconnect callback is required.");
        }
        if (maxAttempts < 0 || initialDelayMillis < 0
                || maxDelayMillis < initialDelayMillis) {
            throw new IllegalArgumentException("Invalid reconnect limits.");
        }
        this.callback = callback;
        this.listener = listener;
        this.maxAttempts = maxAttempts;
        this.initialDelayMillis = initialDelayMillis;
        this.maxDelayMillis = maxDelayMillis;
    }

    public synchronized void setEnabled(boolean value) {
        enabled = value;
        if (!value) {
            cancelPending("Auto reconnect disabled.");
        }
    }

    /** Call when the user explicitly starts a connection attempt. */
    public synchronized void onUserStarted() {
        userStopped = false;
        attempts = 0;
        cancelPending(null);
    }

    /** Call when the engine confirms a real, working connection. */
    public synchronized void onConnected() {
        userStopped = false;
        attempts = 0;
        cancelPending(null);
    }

    /**
     * Call with true only for an intentional user stop. Unexpected failures
     * should pass false so a retry may be scheduled.
     */
    public synchronized void onDisconnected(boolean intentionalUserStop) {
        if (intentionalUserStop) {
            userStopped = true;
            attempts = 0;
            cancelPending("Connection stopped by user.");
            return;
        }
        if (!enabled || userStopped) {
            return;
        }
        scheduleNext();
    }

    public synchronized void stop() {
        userStopped = true;
        attempts = 0;
        cancelPending("Reconnect stopped.");
    }

    public synchronized int getAttempts() {
        return attempts;
    }

    public synchronized void release() {
        userStopped = true;
        cancelPending(null);
        handler.removeCallbacksAndMessages(null);
    }

    private void scheduleNext() {
        if (!enabled || userStopped || pending != null) {
            return;
        }
        if (attempts >= maxAttempts) {
            notifyStopped("Maximum reconnect attempts reached.");
            return;
        }

        final int nextAttempt = attempts + 1;
        long delay = calculateDelay(nextAttempt);
        attempts = nextAttempt;

        pending = new Runnable() {
            @Override
            public void run() {
                synchronized (AutoReconnectController.this) {
                    pending = null;
                    if (!enabled || userStopped) {
                        return;
                    }
                }
                callback.reconnect(nextAttempt);
            }
        };
        handler.postDelayed(pending, delay);

        if (listener != null) {
            listener.onReconnectScheduled(nextAttempt, delay);
        }
    }

    private long calculateDelay(int attempt) {
        if (initialDelayMillis == 0) {
            return 0;
        }
        long delay = initialDelayMillis;
        for (int i = 1; i < attempt && delay < maxDelayMillis; i++) {
            if (delay > maxDelayMillis / 2) {
                delay = maxDelayMillis;
            } else {
                delay *= 2;
            }
        }
        return Math.min(delay, maxDelayMillis);
    }

    private void cancelPending(String reason) {
        if (pending != null) {
            handler.removeCallbacks(pending);
            pending = null;
        }
        if (reason != null) {
            notifyStopped(reason);
        }
    }

    private void notifyStopped(String reason) {
        if (listener != null) {
            listener.onReconnectStopped(reason);
        }
    }
}
