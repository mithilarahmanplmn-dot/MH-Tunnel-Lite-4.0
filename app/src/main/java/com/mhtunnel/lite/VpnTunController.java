package com.mhtunnel.lite;

import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import java.io.Closeable;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VpnTunController implements Closeable {

    public interface PacketTransport extends Closeable {
        void sendPacket(byte[] packet, int length) throws IOException;
        byte[] receivePacket() throws IOException;
        boolean isReady();
    }

    public interface Listener {
        void onTunStarted();
        void onTunStopped();
        void onTunError(String message, Throwable error);
    }

    private static final int MTU = 1500;
    private static final String VPN_ADDRESS = "10.77.0.2";
    private static final String DNS_PRIMARY = "1.1.1.1";
    private static final String DNS_SECONDARY = "8.8.8.8";

    private final VpnService service;
    private final PacketTransport transport;
    private final Listener listener;

    private final AtomicBoolean running =
            new AtomicBoolean(false);

    private final AtomicBoolean transportClosed =
            new AtomicBoolean(false);

    private final Object shutdownLock = new Object();

    private ParcelFileDescriptor tun;
    private Thread outboundThread;
    private Thread inboundThread;

    public VpnTunController(
            VpnService service,
            PacketTransport transport,
            Listener listener) {

        if (service == null) {
            throw new IllegalArgumentException("service is null");
        }

        if (transport == null) {
            throw new IllegalArgumentException("transport is null");
        }

        this.service = service;
        this.transport = transport;
        this.listener = listener;
    }

    public synchronized void start() throws IOException {

        if (running.get()) {
            return;
        }

        if (transportClosed.get()) {
            throw new IOException(
                    "Transport is already closed.");
        }

        if (!transport.isReady()) {
            throw new IOException(
                    "Transport is not ready.");
        }

        VpnService.Builder builder =
                service.new Builder()
                        .setSession("MH Tunnel Lite")
                        .setMtu(MTU)
                        .addAddress(VPN_ADDRESS, 32)
                        .addDnsServer(DNS_PRIMARY)
                        .addDnsServer(DNS_SECONDARY)
                        .addRoute("0.0.0.0", 0);

        ParcelFileDescriptor established =
                builder.establish();

        if (established == null) {
            throw new IOException(
                    "Android could not establish VPN interface.");
        }

        tun = established;
        running.set(true);

        try {
            outboundThread = new Thread(
                    () -> readTunAndSend(established),
                    "MHTun-Outbound"
            );

            inboundThread = new Thread(
                    () -> receiveAndWriteTun(established),
                    "MHTun-Inbound"
            );

            outboundThread.start();
            inboundThread.start();

            if (listener != null) {
                listener.onTunStarted();
            }

        } catch (RuntimeException error) {
            stopInternal(true);
            throw new IOException(
                    "Unable to start TUN packet workers.",
                    error
            );
        }
    }

    private void readTunAndSend(
            ParcelFileDescriptor activeTun) {

        FileDescriptor descriptor =
                activeTun.getFileDescriptor();

        FileInputStream input =
                new FileInputStream(descriptor);

        try {
            while (running.get()) {

                byte[] buffer = new byte[MTU];

                int count = input.read(buffer);

                if (count < 0) {
                    break;
                }

                if (count == 0) {
                    continue;
                }

                validateIpPacket(buffer, count);

                transport.sendPacket(
                        copyOf(buffer, count),
                        count
                );
            }

        } catch (IOException | RuntimeException error) {

            if (running.get()) {
                reportError(
                        "TUN outbound packet pump failed.",
                        error
                );
            }

        } finally {
            stopInternal(true);
        }
    }

    private void receiveAndWriteTun(
            ParcelFileDescriptor activeTun) {

        FileDescriptor descriptor =
                activeTun.getFileDescriptor();

        FileOutputStream output =
                new FileOutputStream(descriptor);

        try {
            while (running.get()) {

                byte[] packet =
                        transport.receivePacket();

                if (packet == null) {
                    break;
                }

                if (packet.length == 0
                        || packet.length > MTU) {

                    throw new IOException(
                            "Invalid remote packet size.");
                }

                validateIpPacket(
                        packet,
                        packet.length
                );

                output.write(packet);
                output.flush();
            }

        } catch (IOException | RuntimeException error) {

            if (running.get()) {
                reportError(
                        "TUN inbound packet pump failed.",
                        error
                );
            }

        } finally {
            stopInternal(true);
        }
    }

    private static void validateIpPacket(
            byte[] packet,
            int length) throws IOException {

        if (packet == null || length < 20
                || length > packet.length) {

            throw new IOException(
                    "Invalid IP packet.");
        }

        int version =
                (packet[0] >>> 4) & 0x0F;

        if (version == 4) {

            int headerLength =
                    (packet[0] & 0x0F) * 4;

            if (headerLength < 20
                    || length < headerLength) {

                throw new IOException(
                        "Malformed IPv4 header.");
            }

            int totalLength =
                    ((packet[2] & 0xFF) << 8)
                            | (packet[3] & 0xFF);

            if (totalLength < headerLength
                    || totalLength > length) {

                throw new IOException(
                        "Malformed IPv4 packet length.");
            }

        } else if (version == 6) {

            if (length < 40) {
                throw new IOException(
                        "Malformed IPv6 header.");
            }

            int payloadLength =
                    ((packet[4] & 0xFF) << 8)
                            | (packet[5] & 0xFF);

            if (40 + payloadLength > length) {
                throw new IOException(
                        "Malformed IPv6 packet length.");
            }

        } else {
            throw new IOException(
                    "Unsupported IP packet version.");
        }
    }

    private static byte[] copyOf(
            byte[] source,
            int length) {

        byte[] result = new byte[length];

        System.arraycopy(
                source,
                0,
                result,
                0,
                length
        );

        return result;
    }

    private void reportError(
            String message,
            Throwable error) {

        if (listener != null) {
            listener.onTunError(message, error);
        }
    }

    private void stopInternal(boolean closeTransport) {

        synchronized (shutdownLock) {

            boolean wasRunning =
                    running.getAndSet(false);

            if (wasRunning) {

                ParcelFileDescriptor oldTun;

                synchronized (this) {
                    oldTun = tun;
                    tun = null;
                }

                closeQuietly(oldTun);
            }

            if (closeTransport
                    && transportClosed.compareAndSet(
                            false,
                            true)) {

                closeQuietly(transport);
            }

            if (wasRunning && listener != null) {
                listener.onTunStopped();
            }
        }
    }

    public synchronized boolean isRunning() {
        return running.get();
    }

    @Override
    public void close() {
        stopInternal(true);
    }

    private static void closeQuietly(
            Closeable closeable) {

        if (closeable == null) {
            return;
        }

        try {
            closeable.close();
        } catch (IOException ignored) {
            // Best-effort cleanup.
        }
    }
}
