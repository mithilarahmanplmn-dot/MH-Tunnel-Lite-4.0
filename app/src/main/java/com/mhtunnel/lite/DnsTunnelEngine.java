package com.mhtunnel.lite;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Java lifecycle adapter for a native DNSTT client.
 *
 * The native client library is intentionally not bundled in this source-only package.
 * Add a tested libmhtunnel_dnstt.so for each supported Android ABI, implementing the
 * JNI methods below, before enabling this engine in the app. Until then start() reports
 * ENGINE_UNAVAILABLE and never reports a successful tunnel.
 */
public final class DnsTunnelEngine implements Closeable {
    public enum State { STOPPED, STARTING, RUNNING, ENGINE_UNAVAILABLE, ERROR }

    public interface Listener {
        void onStateChanged(State state, String detail);
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile Listener listener;
    private volatile Future<?> startTask;
    private volatile long nativeHandle;
    private volatile State state = State.STOPPED;

    public void setListener(Listener value) { listener = value; }
    public State getState() { return state; }
    public boolean isRunning() { return state == State.RUNNING && nativeHandle != 0; }

    public synchronized void start(final DnsTunnelConfig config) {
        if (config == null) throw new IllegalArgumentException("DNSTT config is required");
        if (closed.get()) throw new IllegalStateException("DNSTT engine is closed");
        stop();
        publish(State.STARTING, "DNSTT native engine starting");
        startTask = worker.submit(new Runnable() {
            @Override public void run() {
                try {
                    NativeBridge.ensureLoaded();
                    long handle = NativeBridge.nativeStart(
                            config.tunnelDomain,
                            config.resolverAddress,
                            config.resolverPort,
                            config.publicKey,
                            config.username,
                            config.mtu,
                            config.connectTimeoutMs);
                    if (handle == 0) throw new IOException("Native DNSTT client did not return a session");
                    nativeHandle = handle;
                    publish(State.RUNNING, "Native DNSTT client reports an active session");
                } catch (UnsatisfiedLinkError e) {
                    publish(State.ENGINE_UNAVAILABLE,
                            "DNSTT native library is missing. Add tested libmhtunnel_dnstt.so for this ABI.");
                } catch (Throwable e) {
                    publish(State.ERROR, safeMessage(e));
                }
            }
        });
    }

    public synchronized void stop() {
        Future<?> task = startTask;
        if (task != null) task.cancel(true);
        long handle = nativeHandle;
        nativeHandle = 0;
        if (handle != 0) {
            try {
                NativeBridge.nativeStop(handle);
            } catch (UnsatisfiedLinkError ignored) {
                // Native library may have been removed or failed to load.
            }
        }
        publish(State.STOPPED, "DNSTT stopped");
    }

    private void publish(State next, String detail) {
        state = next;
        Listener callback = listener;
        if (callback != null) callback.onStateChanged(next, detail);
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName() : message;
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        stop();
        worker.shutdownNow();
    }

    private static final class NativeBridge {
        private static volatile boolean loaded;

        static synchronized void ensureLoaded() {
            if (!loaded) {
                System.loadLibrary("mhtunnel_dnstt");
                loaded = true;
            }
        }

        static native long nativeStart(String tunnelDomain, String resolverAddress,
                                       int resolverPort, String publicKey, String username,
                                       int mtu, int connectTimeoutMs) throws Exception;
        static native void nativeStop(long handle);
    }
}
