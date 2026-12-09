package com.mhtunnel.lite;

/** Validated VLESS / VMess / Trojan profile. Secret fields must come from secure storage. */
public final class XrayProfile {
    public enum Protocol { VLESS, VMESS, TROJAN }
    public enum Network { TCP, WS, GRPC }

    public final String name;
    public final Protocol protocol;
    public final String server;
    public final int port;
    public final String userId;
    public final String password;
    public final String security;
    public final Network network;
    public final String pathOrService;
    public final String hostHeader;
    public final boolean tls;
    public final String sni;
    public final String fingerprint;
    public final int connectTimeoutMs;

    private XrayProfile(Builder b) {
        name=b.name; protocol=b.protocol; server=b.server; port=b.port;
        userId=b.userId; password=b.password; security=b.security;
        network=b.network; pathOrService=b.pathOrService; hostHeader=b.hostHeader;
        tls=b.tls; sni=b.sni; fingerprint=b.fingerprint;
        connectTimeoutMs=b.connectTimeoutMs;
    }

    public static final class Builder {
        private String name;
        private Protocol protocol;
        private String server;
        private int port;
        private String userId;
        private String password;
        private String security = "auto";
        private Network network = Network.TCP;
        private String pathOrService = "";
        private String hostHeader = "";
        private boolean tls;
        private String sni = "";
        private String fingerprint = "";
        private int connectTimeoutMs = 15000;

        public Builder name(String v){name=v;return this;}
        public Builder protocol(Protocol v){protocol=v;return this;}
        public Builder server(String v){server=v;return this;}
        public Builder port(int v){port=v;return this;}
        public Builder userId(String v){userId=v;return this;}
        public Builder password(String v){password=v;return this;}
        public Builder security(String v){security=v;return this;}
        public Builder network(Network v){network=v;return this;}
        public Builder pathOrService(String v){pathOrService=v;return this;}
        public Builder hostHeader(String v){hostHeader=v;return this;}
        public Builder tls(boolean v){tls=v;return this;}
        public Builder sni(String v){sni=v;return this;}
        public Builder fingerprint(String v){fingerprint=v;return this;}
        public Builder connectTimeoutMs(int v){connectTimeoutMs=v;return this;}

        public XrayProfile build() {
            if (name==null || name.trim().isEmpty() || name.length()>80)
                throw new IllegalArgumentException("Profile name is required (max 80 chars)");
            if (protocol==null) throw new IllegalArgumentException("Protocol is required");
            if (server==null || server.trim().isEmpty() || server.length()>253 ||
                    server.indexOf(' ')>=0 || hasLineBreak(server))
                throw new IllegalArgumentException("Invalid server address");
            if (port<1 || port>65535) throw new IllegalArgumentException("Port must be 1-65535");
            if (protocol==Protocol.TROJAN) {
                if (password==null || password.isEmpty())
                    throw new IllegalArgumentException("Trojan password is required");
            } else if (userId==null || !userId.matches(
                    "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
                throw new IllegalArgumentException("VLESS/VMess user ID must be a UUID");
            }
            if (security==null || !(security.equals("auto") || security.equals("none") ||
                    security.equals("aes-128-gcm") || security.equals("chacha20-poly1305")))
                throw new IllegalArgumentException("Unsupported encryption/security setting");
            if (network==null) throw new IllegalArgumentException("Network is required");
            if (pathOrService==null || pathOrService.length()>1024 ||
                    hasLineBreak(pathOrService)) throw new IllegalArgumentException("Invalid path/service");
            if (hostHeader==null || hostHeader.length()>253 || hasLineBreak(hostHeader))
                throw new IllegalArgumentException("Invalid Host header");
            if (sni==null || sni.length()>253 || hasLineBreak(sni))
                throw new IllegalArgumentException("Invalid SNI");
            if (fingerprint==null || fingerprint.length()>64 || hasLineBreak(fingerprint))
                throw new IllegalArgumentException("Invalid TLS fingerprint");
            if (connectTimeoutMs<1000 || connectTimeoutMs>120000)
                throw new IllegalArgumentException("Timeout must be 1000-120000 ms");
            if (network!=Network.TCP && pathOrService.trim().isEmpty())
                throw new IllegalArgumentException("WebSocket path or gRPC service name is required");
            return new XrayProfile(this);
        }
        private static boolean hasLineBreak(String v) {
            return v.indexOf('\r')>=0 || v.indexOf('\n')>=0;
        }
    }
}
