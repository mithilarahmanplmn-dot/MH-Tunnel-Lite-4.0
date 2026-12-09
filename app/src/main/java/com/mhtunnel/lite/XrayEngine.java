package com.mhtunnel.lite;

import java.io.Closeable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** Lifecycle coordinator for a real Xray core adapter. */
public final class XrayEngine implements Closeable {
    public enum State { STOPPED, STARTING, RUNNING, ENGINE_UNAVAILABLE, ERROR }

    public interface Listener {
        void onStateChanged(State state, String detail);
        void onTraffic(long uploadBytes, long downloadBytes);
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final XrayCoreAdapter adapter;
    private volatile Listener listener;
    private volatile XrayCoreAdapter.Session session;
    private volatile Future<?> startTask;
    private volatile State state = State.STOPPED;

    public XrayEngine(XrayCoreAdapter adapter) {
        this.adapter = adapter;
    }

    public void setListener(Listener value) { listener=value; }
    public State getState() { return state; }
    public boolean isRunning() {
        XrayCoreAdapter.Session current=session;
        return state==State.RUNNING && current!=null && current.isReady();
    }

    public synchronized void start(final XrayProfile profile) {
        if (profile==null) throw new IllegalArgumentException("Xray profile is required");
        if (closed.get()) throw new IllegalStateException("Xray engine is closed");
        stop();
        if (adapter==null) {
            publish(State.ENGINE_UNAVAILABLE,
                    "No Xray/libXray core adapter is installed for this build.");
            return;
        }
        publish(State.STARTING, "Starting Xray core");
        startTask=worker.submit(new Runnable() {
            @Override public void run() {
                try {
                    XrayCoreAdapter.Session created=adapter.start(profile,
                            new XrayCoreAdapter.Callback() {
                        @Override public void onReady() {
                            XrayCoreAdapter.Session current=session;
                            if (current!=null && current.isReady())
                                publish(State.RUNNING, "Xray core is ready");
                        }
                        @Override public void onError(String message, Throwable error) {
                            publish(State.ERROR, message==null ? "Xray core error" : message);
                            stopSession();
                        }
                    });
                    if (created==null) throw new IllegalStateException("Xray adapter returned no session");
                    session=created;
                    if (created.isReady()) publish(State.RUNNING, "Xray core is ready");
                } catch (Throwable error) {
                    publish(State.ERROR, safeMessage(error));
                    stopSession();
                }
            }
        });
    }

    /** Call periodically from a foreground service while RUNNING to publish byte counters. */
    public void publishTrafficStats() {
        XrayCoreAdapter.Session current=session;
        if (current==null || !current.isReady()) return;
        Listener cb=listener;
        if (cb!=null) cb.onTraffic(current.getUploadBytes(), current.getDownloadBytes());
    }

    public synchronized void stop() {
        Future<?> task=startTask;
        if (task!=null) task.cancel(true);
        stopSession();
        publish(State.STOPPED, "Xray stopped");
    }

    private synchronized void stopSession() {
        XrayCoreAdapter.Session old=session;
        session=null;
        if (old!=null) {
            try { old.stop(); } catch (RuntimeException ignored) { }
        }
    }

    private void publish(State next, String detail) {
        state=next;
        Listener cb=listener;
        if (cb!=null) cb.onStateChanged(next, detail);
    }

    private static String safeMessage(Throwable error) {
        String message=error.getMessage();
        return message==null || message.trim().isEmpty()
                ? error.getClass().getSimpleName() : message;
    }

    @Override public void close() {
        if (!closed.compareAndSet(false,true)) return;
        stop();
        worker.shutdownNow();
    }
}
