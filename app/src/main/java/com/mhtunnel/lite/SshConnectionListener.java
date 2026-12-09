package com.mhtunnel.lite;

/** Connection callbacks are delivered on the worker thread. Post to the main thread before updating Views. */
public interface SshConnectionListener {
    void onConnecting(String host, int port);
    void onConnected(String host, int port);
    void onDisconnected(String reason);
    void onError(String message, Throwable error);
}
