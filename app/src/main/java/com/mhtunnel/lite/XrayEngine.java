package com.mhtunnel.lite;

import java.io.Closeable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

public final class XrayEngine implements Closeable {

    public enum State {
        STOPPED,
        STARTING,
        RUNNING,
        ENGINE_UNAVAILABLE,
        ERROR
    }

    public interface Listener {
        void onStateChanged(State state, String detail);
        void onTraffic(long uploadBytes, long downloadBytes);
    }

    private final ExecutorService worker =
            Executors.newSingleThreadExecutor();

    private final AtomicBoolean closed =
            new AtomicBoolean(false);

    private final Object lock = new Object();

    private final XrayCoreAdapter adapter;

    private volatile Listener listener;
    private volatile XrayCoreAdapter.Session session;
    private volatile Future<?> startTask;
    private volatile State state = State.STOPPED;

    private long generation = 0;

    public XrayEngine(XrayCoreAdapter adapter) {
        this.adapter = adapter;
    }

    public void setListener(Listener value) {
        listener = value;
    }

    public State getState() {
        return state;
    }

    public boolean isRunning() {
        return state == State.RUNNING && session != null;
    }

    public void start(final XrayProfile profile) {

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Xray profile is required");
        }

        if (closed.get()) {
            throw new IllegalStateException(
                    "Xray engine is closed");
        }

        final long requestId;

        synchronized (lock) {

            if (closed.get()) {
                throw new IllegalStateException(
                        "Xray engine is closed");
            }

            stopLocked();

            requestId = ++generation;

            if (adapter == null) {
                publish(
                        State.ENGINE_UNAVAILABLE,
                        "No Xray/libXray adapter is installed."
                );
                return;
            }

            publish(
                    State.STARTING,
                    "Starting Xray core"
            );

            startTask = worker.submit(
                    () -> startInternal(profile, requestId)
            );
        }
    }

    private void startInternal(
            XrayProfile profile,
            long requestId) {

        final AtomicBoolean readyReceived =
                new AtomicBoolean(false);

        final AtomicBoolean callbackFailed =
                new AtomicBoolean(false);

        try {

            XrayCoreAdapter.Session created =
                    adapter.start(
                            profile,
                            new XrayCoreAdapter.Callback() {

                @Override
                public void onReady() {

                    if (callbackFailed.get()) {
                        return;
                    }

                    readyReceived.set(true);

                    synchronized (lock) {

                        if (closed.get()
                                || requestId != generation
                                || callbackFailed.get()) {
                            return;
                        }

                        XrayCoreAdapter.Session current = session;

                        if (current != null) {
                            publish(
                                    State.RUNNING,
                                    "Xray core is ready"
                            );
                        }
                    }
                }

                @Override
                public void onError(
                        String message,
                        Throwable error) {

                    callbackFailed.set(true);

                    synchronized (lock) {

                        if (requestId != generation
                                || closed.get()) {
                            return;
                        }

                        String detail = message;

                        if (detail == null
                                || detail.trim().isEmpty()) {
                            detail = error == null
                                    ? "Xray core error"
                                    : safeMessage(error);
                        }

                        publish(State.ERROR, detail);

                        stopSessionLocked();
                    }
                }
            });

            if (created == null) {
                throw new IllegalStateException(
                        "Xray adapter returned no session");
            }

            synchronized (lock) {

                if (closed.get()
                        || requestId != generation
                        || callbackFailed.get()) {

                    created.stop();
                    return;
                }

                session = created;

                /*
                 * onReady() may arrive before adapter.start()
                 * returns. Check the recorded callback here.
                 */
                if (readyReceived.get()) {
                    publish(
                            State.RUNNING,
                            "Xray core is ready"
                    );
                }
            }

        } catch (Throwable error) {

            synchronized (lock) {

                if (requestId != generation
                        || closed.get()) {
                    return;
                }

                publish(
                        State.ERROR,
                        safeMessage(error)
                );

                stopSessionLocked();
            }
        }
    }

    public void publishTrafficStats() {

        XrayCoreAdapter.Session current = session;

        if (current == null
                || state != State.RUNNING) {
            return;
        }

        Listener callback = listener;

        if (callback == null) {
            return;
        }

        try {

            callback.onTraffic(
                    current.getUploadBytes(),
                    current.getDownloadBytes()
            );

        } catch (RuntimeException ignored) {
            // Ignore temporary statistics errors.
        }
    }

    public void stop() {

        synchronized (lock) {

            generation++;

            stopLocked();

            publish(
                    State.STOPPED,
                    "Xray stopped"
            );
        }
    }

    private void stopLocked() {

        Future<?> task = startTask;
        startTask = null;

        if (task != null) {
            task.cancel(true);
        }

        stopSessionLocked();
    }

    private void stopSessionLocked() {

        XrayCoreAdapter.Session old = session;
        session = null;

        if (old != null) {

            try {
                old.stop();

            } catch (RuntimeException ignored) {
                // Native stop errors must not crash the app.
            }
        }
    }

    private void publishIfCurrent(
            long requestId,
            State next,
            String detail) {

        synchronized (lock) {

            if (requestId != generation
                    || closed.get()) {
                return;
            }

            publish(next, detail);
        }
    }

    private void publish(
            State next,
            String detail) {

        state = next;

        Listener callback = listener;

        if (callback != null) {

            try {
                callback.onStateChanged(next, detail);

            } catch (RuntimeException ignored) {
                // Listener errors must not crash the engine.
            }
        }
    }

    private static String safeMessage(Throwable error) {

        if (error == null) {
            return "Unknown Xray error";
        }

        String message = error.getMessage();

        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName()
                : message;
    }

    @Override
    public void close() {

        if (!closed.compareAndSet(false, true)) {
            return;
        }

        synchronized (lock) {

            generation++;

            stopLocked();

            publish(
                    State.STOPPED,
                    "Xray engine closed"
            );
        }

        worker.shutdownNow();
    }
}
