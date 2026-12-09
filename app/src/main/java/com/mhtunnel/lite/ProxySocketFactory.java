package com.mhtunnel.lite;

import com.jcraft.jsch.SocketFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import android.util.Base64;

/**
 * Connects JSch to an SSH server through HTTP CONNECT, SOCKS4/4a or SOCKS5.
 * This is a TCP socket proxy only; it is not an IP-packet VPN transport.
 */
public final class ProxySocketFactory implements SocketFactory {
    private static final int MAX_HTTP_HEADER = 16384;
    private final ProxyConfig config;

    public ProxySocketFactory(ProxyConfig config) {
        if (config == null) throw new IllegalArgumentException("Proxy config is required");
        this.config = config;
    }

    @Override
    public Socket createSocket(String targetHost, int targetPort) throws IOException {
        if (targetHost == null || targetHost.trim().isEmpty())
            throw new IOException("SSH destination host is required");
        if (targetPort < 1 || targetPort > 65535)
            throw new IOException("SSH destination port must be 1-65535");

        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(config.host, config.port), config.timeoutMs);
            socket.setSoTimeout(config.timeoutMs);
            if (config.type == ProxyConfig.Type.HTTP_CONNECT) {
                httpConnect(socket, targetHost, targetPort);
            } else if (config.type == ProxyConfig.Type.SOCKS4) {
                socks4(socket, targetHost, targetPort);
            } else {
                socks5(socket, targetHost, targetPort);
            }
            socket.setSoTimeout(0);
            return socket;
        } catch (IOException | RuntimeException e) {
            try { socket.close(); } catch (IOException ignored) { }
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Proxy connection failed", e);
        }
    }

    @Override public InputStream getInputStream(Socket socket) throws IOException {
        return socket.getInputStream();
    }

    @Override public OutputStream getOutputStream(Socket socket) throws IOException {
        return socket.getOutputStream();
    }

    private void httpConnect(Socket socket, String targetHost, int targetPort) throws IOException {
        String authority = formatAuthority(targetHost, targetPort);
        StringBuilder request = new StringBuilder()
                .append("CONNECT ").append(authority).append(" HTTP/1.1\r\n")
                .append("Host: ").append(authority).append("\r\n")
                .append("Proxy-Connection: Keep-Alive\r\n");
        if (config.username != null) {
            String raw = config.username + ":" + config.password;
            String encoded = Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            request.append("Proxy-Authorization: Basic ").append(encoded).append("\r\n");
        }
        request.append("\r\n");
        OutputStream out = socket.getOutputStream();
        out.write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
        out.flush();

        String headers = readHttpHeaders(socket.getInputStream());
        String firstLine = headers.substring(0, headers.indexOf("\r\n"));
        String[] parts = firstLine.split(" ", 3);
        if (parts.length < 2 || !parts[1].matches("[0-9]{3}"))
            throw new IOException("Invalid HTTP proxy response");
        int status = Integer.parseInt(parts[1]);
        if (status < 200 || status >= 300)
            throw new IOException("HTTP proxy CONNECT rejected (status " + status + ")");
    }

    private static String readHttpHeaders(InputStream in) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int matched = 0;
        while (data.size() < MAX_HTTP_HEADER) {
            int value = in.read();
            if (value < 0) throw new IOException("Proxy closed during HTTP CONNECT");
            data.write(value);
            if ((matched == 0 && value == '\r') ||
                (matched == 1 && value == '\n') ||
                (matched == 2 && value == '\r') ||
                (matched == 3 && value == '\n')) {
                matched++;
                if (matched == 4) return data.toString("ISO-8859-1");
            } else {
                matched = value == '\r' ? 1 : 0;
            }
        }
        throw new IOException("HTTP proxy response headers are too large");
    }

    private void socks4(Socket socket, String targetHost, int targetPort) throws IOException {
        OutputStream out = socket.getOutputStream();
        InputStream in = socket.getInputStream();
        String user = config.username == null ? "" : config.username;
        if (user.indexOf('\0') >= 0) throw new IOException("Invalid SOCKS4 user ID");
        ByteArrayOutputStream request = new ByteArrayOutputStream();
        request.write(4); // SOCKS4
        request.write(1); // CONNECT
        request.write((targetPort >>> 8) & 0xff);
        request.write(targetPort & 0xff);
        request.write(0); request.write(0); request.write(0); request.write(1); // SOCKS4a sentinel
        request.write(user.getBytes(StandardCharsets.UTF_8));
        request.write(0);
        if (config.remoteDns) {
            request.write(targetHost.getBytes(StandardCharsets.UTF_8));
            request.write(0);
        } else {
            // Local DNS mode resolves the destination before sending SOCKS4.
            byte[] address = java.net.InetAddress.getByName(targetHost).getAddress();
            if (address.length != 4) throw new IOException("SOCKS4 requires an IPv4 destination");
            byte[] bytes = request.toByteArray();
            bytes[4] = address[0]; bytes[5] = address[1]; bytes[6] = address[2]; bytes[7] = address[3];
            request.reset(); request.write(bytes);
        }
        out.write(request.toByteArray());
        out.flush();
        byte[] response = readFully(in, 8);
        if ((response[0] & 0xff) != 0 || (response[1] & 0xff) != 90)
            throw new IOException("SOCKS4 CONNECT rejected (reply " + (response[1] & 0xff) + ")");
    }

    private void socks5(Socket socket, String targetHost, int targetPort) throws IOException {
        InputStream in = socket.getInputStream();
        OutputStream out = socket.getOutputStream();

        boolean hasAuth = config.username != null;
        out.write(new byte[] {5, (byte) (hasAuth ? 2 : 1), 0, 2});
        out.flush();
        byte[] method = readFully(in, 2);
        if ((method[0] & 0xff) != 5) throw new IOException("Invalid SOCKS5 greeting response");
        int selected = method[1] & 0xff;
        if (selected == 0xff) throw new IOException("SOCKS5 proxy has no acceptable authentication method");
        if (selected == 2) {
            if (!hasAuth) throw new IOException("SOCKS5 proxy requires username/password");
            byte[] user = config.username.getBytes(StandardCharsets.UTF_8);
            byte[] pass = config.password.getBytes(StandardCharsets.UTF_8);
            if (user.length > 255 || pass.length > 255) throw new IOException("SOCKS5 credentials too long");
            out.write(1); out.write(user.length); out.write(user); out.write(pass.length); out.write(pass);
            out.flush();
            byte[] auth = readFully(in, 2);
            if ((auth[0] & 0xff) != 1 || (auth[1] & 0xff) != 0)
                throw new IOException("SOCKS5 username/password authentication failed");
        } else if (selected != 0) {
            throw new IOException("SOCKS5 proxy selected unsupported authentication");
        }

        ByteArrayOutputStream request = new ByteArrayOutputStream();
        request.write(5); request.write(1); request.write(0); // VER CMD RSV
        if (config.remoteDns) {
            byte[] domain = targetHost.getBytes(StandardCharsets.UTF_8);
            if (domain.length == 0 || domain.length > 255) throw new IOException("Invalid SOCKS5 destination name");
            request.write(3); request.write(domain.length); request.write(domain);
        } else {
            byte[] address = java.net.InetAddress.getByName(targetHost).getAddress();
            if (address.length == 4) {
                request.write(1); request.write(address);
            } else if (address.length == 16) {
                request.write(4); request.write(address);
            } else {
                throw new IOException("Unsupported destination address");
            }
        }
        request.write((targetPort >>> 8) & 0xff);
        request.write(targetPort & 0xff);
        out.write(request.toByteArray());
        out.flush();

        byte[] head = readFully(in, 4);
        if ((head[0] & 0xff) != 5) throw new IOException("Invalid SOCKS5 connect response");
        int reply = head[1] & 0xff;
        if (reply != 0) throw new IOException("SOCKS5 CONNECT rejected (reply " + reply + ")");
        int atyp = head[3] & 0xff;
        int addressLength;
        if (atyp == 1) addressLength = 4;
        else if (atyp == 4) addressLength = 16;
        else if (atyp == 3) addressLength = readFully(in, 1)[0] & 0xff;
        else throw new IOException("Invalid SOCKS5 bound address type");
        readFully(in, addressLength + 2); // bound address and port
    }

    private static byte[] readFully(InputStream in, int length) throws IOException {
        byte[] result = new byte[length];
        int offset = 0;
        while (offset < length) {
            int count = in.read(result, offset, length - offset);
            if (count < 0) throw new IOException("Proxy closed during handshake");
            offset += count;
        }
        return result;
    }

    private static String formatAuthority(String host, int port) throws IOException {
        if (host.indexOf('\r') >= 0 || host.indexOf('\n') >= 0 || host.indexOf('/') >= 0)
            throw new IOException("Invalid destination host");
        String formatted = host.indexOf(':') >= 0 && !host.startsWith("[") ? "[" + host + "]" : host;
        return formatted + ":" + port;
    }
}
