package com.mhtunnel.lite;

/** Validated settings for a DNSTT client. Secrets should be loaded from secure storage. */
public final class DnsTunnelConfig {
    public final String tunnelDomain;
    public final String resolverAddress;
    public final int resolverPort;
    public final String publicKey;
    public final String username;
    public final int mtu;
    public final int connectTimeoutMs;

    private DnsTunnelConfig(Builder b) {
        tunnelDomain = b.tunnelDomain;
        resolverAddress = b.resolverAddress;
        resolverPort = b.resolverPort;
        publicKey = b.publicKey;
        username = b.username;
        mtu = b.mtu;
        connectTimeoutMs = b.connectTimeoutMs;
    }

    public static final class Builder {
        private String tunnelDomain;
        private String resolverAddress;
        private int resolverPort = 53;
        private String publicKey;
        private String username = "mhtunnel";
        private int mtu = 1200;
        private int connectTimeoutMs = 30000;

        public Builder tunnelDomain(String v) { tunnelDomain = v; return this; }
        public Builder resolverAddress(String v) { resolverAddress = v; return this; }
        public Builder resolverPort(int v) { resolverPort = v; return this; }
        public Builder publicKey(String v) { publicKey = v; return this; }
        public Builder username(String v) { username = v; return this; }
        public Builder mtu(int v) { mtu = v; return this; }
        public Builder connectTimeoutMs(int v) { connectTimeoutMs = v; return this; }

        public DnsTunnelConfig build() {
            if (tunnelDomain == null || tunnelDomain.trim().isEmpty())
                throw new IllegalArgumentException("DNSTT tunnel domain is required");
            String domain = tunnelDomain.trim().toLowerCase(java.util.Locale.US);
            if (domain.length() > 253 || domain.startsWith(".") || domain.endsWith(".") ||
                    !domain.matches("(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))
                throw new IllegalArgumentException("Enter a valid tunnel domain, e.g. tunnel.example.com");
            if (resolverAddress == null || resolverAddress.trim().isEmpty())
                throw new IllegalArgumentException("DNS resolver address is required");
            if (resolverAddress.length() > 253 || resolverAddress.indexOf(' ') >= 0 ||
                    resolverAddress.indexOf('\\n') >= 0 || resolverAddress.indexOf('\\r') >= 0)
                throw new IllegalArgumentException("Invalid DNS resolver address");
            if (resolverPort < 1 || resolverPort > 65535)
                throw new IllegalArgumentException("DNS resolver port must be 1-65535");
            if (publicKey == null || publicKey.trim().isEmpty())
                throw new IllegalArgumentException("DNSTT server public key is required");
            if (publicKey.length() > 4096 || publicKey.indexOf('\\n') >= 0 || publicKey.indexOf('\\r') >= 0)
                throw new IllegalArgumentException("Invalid DNSTT public key");
            if (username == null || username.trim().isEmpty() || username.length() > 128)
                throw new IllegalArgumentException("Invalid tunnel username");
            if (mtu < 576 || mtu > 1400)
                throw new IllegalArgumentException("DNSTT MTU must be 576-1400");
            if (connectTimeoutMs < 1000 || connectTimeoutMs > 120000)
                throw new IllegalArgumentException("Timeout must be 1000-120000 ms");
            return new DnsTunnelConfig(this);
        }
    }
}
