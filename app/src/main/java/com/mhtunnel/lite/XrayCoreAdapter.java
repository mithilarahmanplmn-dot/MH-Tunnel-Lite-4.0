package com.mhtunnel.lite;

/**
 * Boundary to the actual Xray/libXray core.
 *
 * Implement this interface using a tested libXray build for each target ABI.
 * The adapter must start the core, expose a local SOCKS/HTTP inbound or TUN mode,
 * and stop all native resources. Do not claim VPN connected merely because a config
 * was accepted; report RUNNING only after the core confirms readiness.
 */
public interface XrayCoreAdapter {
    interface Session {
        boolean isReady();
        void stop();
        long getUploadBytes();
        long getDownloadBytes();
    }

    interface Callback {
        void onReady();
        void onError(String message, Throwable error);
    }

    Session start(XrayProfile profile, Callback callback) throws Exception;
}
