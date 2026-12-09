package com.mhtunnel.lite;

import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelDirectTCPIP;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;

import java.io.Closeable;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SSH session manager. This provides authenticated SSH sessions and direct-tcpip channels.
 *
 * Important: SSH direct-tcpip forwards TCP streams only. It is NOT a raw IP packet
 * transport and must not be plugged into VpnTunController.PacketTransport.
 * A full-device VPN needs a compatible remote packet gateway plus a packet-to-stream
 * implementation (for example a properly configured SOCKS/tun2socks path).
 */
public final class SshConnectionManager implements Closeable {
    private final Object lock = new Object();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile Session session;
    private volatile Future<?> connectTask;
    private volatile SshConnectionListener listener;

    public void setListener(SshConnectionListener listener) {
        this.listener = listener;
    }

    public boolean isConnected() {
        Session current = session;
        return current != null && current.isConnected();
    }

    public void connect(final SshConfig config) {
        if (config == null) throw new IllegalArgumentException("SSH config is required");
        if (closed.get()) throw new IllegalStateException("Manager is closed");
        disconnect("Replacing previous SSH session");
        connectTask = worker.submit(new Runnable() {
            @Override public void run() {
                notifyConnecting(config);
                try {
                    JSch jsch = new JSch();
                    // Strict checking is mandatory: never silently trust an unknown host key.
                    jsch.setKnownHosts(config.knownHostsPath);
                    if (config.authType == SshConfig.AuthType.PRIVATE_KEY) {
                        jsch.addIdentity("mh-tunnel-imported-key",
                                config.privateKey, null, config.privateKeyPassphrase);
                    }

                    Session newSession = jsch.getSession(config.username, config.host, config.port);
                    if (config.authType == SshConfig.AuthType.PASSWORD) {
                        newSession.setPassword(config.password);
                    }
                    newSession.setConfig("StrictHostKeyChecking", "yes");
                    newSession.setConfig("PreferredAuthentications",
                            config.authType == SshConfig.AuthType.PASSWORD
                                    ? "password,keyboard-interactive"
                                    : "publickey");
                    newSession.setServerAliveInterval(config.keepAliveIntervalMs);
                    newSession.setServerAliveCountMax(config.keepAliveMaxCount);
                    newSession.connect(config.connectTimeoutMs);

                    synchronized (lock) {
                        if (closed.get()) {
                            newSession.disconnect();
                            return;
                        }
                        session = newSession;
                    }
                    SshConnectionListener cb = listener;
                    if (cb != null) cb.onConnected(config.host, config.port);
                } catch (Exception e) {
                    SshConnectionListener cb = listener;
                    if (cb != null) cb.onError(safeMessage(e), e);
                    disconnectInternal("SSH connection failed");
                }
            }
        });
    }

    /**
     * Open an SSH direct-tcpip channel to a destination reachable from the SSH server.
     * Caller owns and must disconnect/close the returned Channel.
     */
    public ChannelDirectTCPIP openDirectTcpip(String destinationHost, int destinationPort,
                                               String originatorAddress, int originatorPort)
            throws JSchException {
        if (destinationHost == null || destinationHost.trim().isEmpty())
            throw new IllegalArgumentException("Destination host is required");
        if (destinationPort < 1 || destinationPort > 65535)
            throw new IllegalArgumentException("Destination port must be 1-65535");
        Session current = session;
        if (current == null || !current.isConnected())
            throw new JSchException("SSH session is not connected");

        Channel channel = current.openChannel("direct-tcpip");
        if (!(channel instanceof ChannelDirectTCPIP)) {
            channel.disconnect();
            throw new JSchException("SSH server does not support direct-tcpip");
        }
        ChannelDirectTCPIP direct = (ChannelDirectTCPIP) channel;
        direct.setHost(destinationHost);
        direct.setPort(destinationPort);
        direct.setOrgIPAddress(originatorAddress == null ? "127.0.0.1" : originatorAddress);
        direct.setOrgPort(originatorPort < 1 || originatorPort > 65535 ? 0 : originatorPort);
        direct.connect(10000);
        return direct;
    }

    public void disconnect(String reason) {
        Future<?> task = connectTask;
        if (task != null) task.cancel(true);
        disconnectInternal(reason == null ? "Disconnected" : reason);
    }

    private void disconnectInternal(String reason) {
        Session old;
        synchronized (lock) {
            old = session;
            session = null;
        }
        if (old != null && old.isConnected()) old.disconnect();
        SshConnectionListener cb = listener;
        if (cb != null && old != null) cb.onDisconnected(reason);
    }

    private void notifyConnecting(SshConfig config) {
        SshConnectionListener cb = listener;
        if (cb != null) cb.onConnecting(config.host, config.port);
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName() : message;
    }

    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        disconnect("Manager closed");
        worker.shutdownNow();
    }
}
