package com.mhtunnel.lite;

import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import java.io.Closeable;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Creates the Android TUN interface and pumps IP packets to/from a real
 * transport implementation. This class does not implement SSH/Xray/DNSTT.
 *
 * IMPORTANT: Start only after a real PacketTransport is connected and ready.
 * A transport that merely accepts packets but does not carry them to a remote
 * peer will not provide internet access.
 */
public final class VpnTunController implements Closeable {
    public interface PacketTransport extends Closeable {
        /** Send one complete IPv4 or IPv6 packet to the remote tunnel peer. */
        void sendPacket(byte[] packet, int length) throws IOException;

        /**
         * Return the next complete IPv4 or IPv6 packet from the remote peer.
         * Return null only when the transport is closing.
         */
        byte[] receivePacket() throws IOException;

        /** Must return true only after remote transport is actually ready. */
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
    private final AtomicBoolean running = new AtomicBoolean(false);

    private ParcelFileDescriptor tun;
    private Thread outboundThread;
    private Thread inboundThread;

    public VpnTunController(
            VpnService service,
            PacketTransport transport,
            Listener listener) {
        if (service == null) throw new IllegalArgumentException("service is null");
        if (transport == null) throw new IllegalArgumentException("transport is null");
        this.service = service;
        this.transport = transport;
        this.listener = listener;
    }

    /**
     * Establishes a full-device TUN route. Call from a worker thread after
     * VpnService.prepare() permission has been granted.
     */
    public synchronized void start() throws IOException {
        if (running.get()) return;

        if (!transport.isReady()) {
            throw new IOException("Tunnel transport is not ready; refusing to route device traffic.");
        }

        VpnService.Builder builder = service.new Builder()
                .setSession("MH Tunnel Lite")
                .setMtu(MTU)
                .addAddress(VPN_ADDRESS, 32)
                .addDnsServer(DNS_PRIMARY)
                .addDnsServer(DNS_SECONDARY)
                .addRoute("0.0.0.0", 0);

        // Add IPv6 only when the selected transport explicitly supports it.
        // This avoids silently blackholing IPv6 traffic.
        ParcelFileDescriptor established = builder.establish();
        if (established == null) {
            throw new IOException("Android could not establish the VPN interface.");
        }

        tun = established;
        running.set(true);

        outboundThread = new Thread(this::readTunAndSend, "MHTun-Outbound");
        inboundThread = new Thread(this::receiveAndWriteTun, "MHTun-Inbound");
        outboundThread.start();
        inboundThread.start();

        if (listener != null) listener.onTunStarted();
    }

    private void readTunAndSend() {
        byte[] buffer = new byte[MTU];
        try (FileInputStream input = new FileInputStream(tun.getFileDescriptor())) {
            while (running.get()) {
                int count = input.read(buffer);
                if (count < 0) break;
                if (count == 0) continue;
                validateIpPacket(buffer, count);
                transport.sendPacket(copyOf(buffer, count), count);
            }
        } catch (IOException | RuntimeException error) {
            reportError("TUN outbound packet pump failed.", error);
        } finally {
            stopInternal(false);
        }
    }

    private void receiveAndWriteTun() {
        try (FileOutputStream output = new FileOutputStream(tun.getFileDescriptor())) {
            while (running.get()) {
                byte[] packet = transport.receivePacket();
                if (packet == null) break;
                if (packet.length == 0 || packet.length > MTU) {
                    throw new IOException("Remote peer returned an invalid packet size.");
                }
                validateIpPacket(packet, packet.length);
                output.write(packet);
                output.flush();
            }
        } catch (IOException | RuntimeException error) {
            if (running.get()) reportError("TUN inbound packet pump failed.", error);
        } finally {
            stopInternal(false);
        }
    }

    private static void validateIpPacket(byte[] packet, int length) throws IOException {
        if (length < 20) throw new IOException("IP packet is shorter than the minimum header.");
        int version = (packet[0] >>> 4) & 0x0F;
        if (version == 4) {
            int headerLength = (packet[0] & 0x0F) * 4;
            if (headerLength < 20 || length < headerLength) {
                throw new IOException("Malformed IPv4 packet header.");
            }
            int totalLength = ((packet[2] & 0xFF) << 8) | (packet[3] & 0xFF);
            if (totalLength < headerLength || totalLength > length) {
                throw new IOException("Malformed IPv4 packet length.");
            }
        } else if (version == 6) {
            if (length < 40) throw new IOException("Malformed IPv6 packet header.");
            int payloadLength = ((packet[4] & 0xFF) << 8) | (packet[5] & 0xFF);
            if (40 + payloadLength > length) {
                throw new IOException("Malformed IPv6 packet length.");
            }
        } else {
            throw new IOException("Unsupported IP packet version: " + version);
        }
    }

    private static byte[] copyOf(byte[] source, int length) {
        byte[] result = new byte[length];
        System.arraycopy(source, 0, result, 0, length);
        return result;
    }

    private void reportError(String message, Throwable error) {
        if (listener != null) listener.onTunError(message, error);
    }

    private void stopInternal(boolean closeTransport) {
        if (!running.getAndSet(false)) return;

        ParcelFileDescriptor oldTun;
        synchronized (this) {
            oldTun = tun;
            tun = null;
        }
        closeQuietly(oldTun);

        if (closeTransport) closeQuietly(transport);

        if (listener != null) listener.onTunStopped();
    }

    public synchronized boolean isRunning() {
        return running.get();
    }

    @Override
    public void close() {
        stopInternal(true);
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (IOException ignored) {
            // Best-effort shutdown.
        }
    }
}
