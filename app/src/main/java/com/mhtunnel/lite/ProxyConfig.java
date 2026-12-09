package com.mhtunnel.lite;

/** Immutable outbound proxy settings. Credentials should come from secure storage. */
public final class ProxyConfig {
    public enum Type { HTTP_CONNECT, SOCKS4, SOCKS5 }

    public final Type type;
    public final String host;
    public final int port;
    public final String username;
    public final String password;
    public final int timeoutMs;
    public final boolean remoteDns;

    private ProxyConfig(Builder b) {
        type = b.type;
        host = b.host;
        port = b.port;
        username = b.username;
        password = b.password;
        timeoutMs = b.timeoutMs;
        remoteDns = b.remoteDns;
    }

    public static final class Builder {
        private Type type = Type.HTTP_CONNECT;
        private String host;
        private int port;
        private String username;
        private String password;
        private int timeoutMs = 15000;
        private boolean remoteDns = true;

        public Builder type(Type value) { type = value; return this; }
        public Builder host(String value) { host = value; return this; }
        public Builder port(int value) { port = value; return this; }
        public Builder username(String value) { username = value; return this; }
        public Builder password(String value) { password = value; return this; }
        public Builder timeoutMs(int value) { timeoutMs = value; return this; }
        public Builder remoteDns(boolean value) { remoteDns = value; return this; }

        public ProxyConfig build() {
            if (type == null) throw new IllegalArgumentException("Proxy type is required");
            if (host == null || host.trim().isEmpty()) throw new IllegalArgumentException("Proxy host is required");
            if (host.indexOf('\r') >= 0 || host.indexOf('\n') >= 0)
                throw new IllegalArgumentException("Invalid proxy host");
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Proxy port must be 1-65535");
            if (timeoutMs < 1000 || timeoutMs > 120000)
                throw new IllegalArgumentException("Proxy timeout must be 1000-120000 ms");
            if ((username == null) != (password == null))
                throw new IllegalArgumentException("Proxy username and password must both be provided");
            if (username != null && (username.length() > 255 || password.length() > 255))
                throw new IllegalArgumentException("Proxy credentials are too long");
            return new ProxyConfig(this);
        }
    }
}
