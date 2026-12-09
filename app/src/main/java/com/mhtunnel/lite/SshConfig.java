package com.mhtunnel.lite;

/**
 * Immutable SSH connection settings.
 * Keep passwords/private-key bytes in memory only; persist secrets with Android Keystore.
 */
public final class SshConfig {
    public enum AuthType { PASSWORD, PRIVATE_KEY }

    public final String host;
    public final int port;
    public final String username;
    public final AuthType authType;
    public final String password;
    public final byte[] privateKey;
    public final byte[] privateKeyPassphrase;
    public final String knownHostsPath;
    public final int connectTimeoutMs;
    public final int keepAliveIntervalMs;
    public final int keepAliveMaxCount;

    private SshConfig(Builder b) {
        host = b.host;
        port = b.port;
        username = b.username;
        authType = b.authType;
        password = b.password;
        privateKey = copy(b.privateKey);
        privateKeyPassphrase = copy(b.privateKeyPassphrase);
        knownHostsPath = b.knownHostsPath;
        connectTimeoutMs = b.connectTimeoutMs;
        keepAliveIntervalMs = b.keepAliveIntervalMs;
        keepAliveMaxCount = b.keepAliveMaxCount;
    }

    private static byte[] copy(byte[] value) {
        return value == null ? null : value.clone();
    }

    public static final class Builder {
        private String host;
        private int port = 22;
        private String username;
        private AuthType authType = AuthType.PASSWORD;
        private String password;
        private byte[] privateKey;
        private byte[] privateKeyPassphrase;
        private String knownHostsPath;
        private int connectTimeoutMs = 15000;
        private int keepAliveIntervalMs = 15000;
        private int keepAliveMaxCount = 3;

        public Builder host(String v) { host = v; return this; }
        public Builder port(int v) { port = v; return this; }
        public Builder username(String v) { username = v; return this; }
        public Builder password(String v) {
            authType = AuthType.PASSWORD; password = v; return this;
        }
        public Builder privateKey(byte[] key, byte[] passphrase) {
            authType = AuthType.PRIVATE_KEY;
            privateKey = copy(key);
            privateKeyPassphrase = copy(passphrase);
            return this;
        }
        public Builder knownHostsPath(String v) { knownHostsPath = v; return this; }
        public Builder connectTimeoutMs(int v) { connectTimeoutMs = v; return this; }
        public Builder keepAlive(int intervalMs, int maxCount) {
            keepAliveIntervalMs = intervalMs; keepAliveMaxCount = maxCount; return this;
        }

        public SshConfig build() {
            if (host == null || host.trim().isEmpty()) throw new IllegalArgumentException("SSH host is required");
            if (port < 1 || port > 65535) throw new IllegalArgumentException("SSH port must be 1-65535");
            if (username == null || username.trim().isEmpty()) throw new IllegalArgumentException("SSH username is required");
            if (knownHostsPath == null || knownHostsPath.trim().isEmpty()) throw new IllegalArgumentException("Import verified known_hosts before connecting");
            if (connectTimeoutMs < 1000 || connectTimeoutMs > 120000) throw new IllegalArgumentException("Timeout must be 1000-120000 ms");
            if (keepAliveIntervalMs < 0 || keepAliveIntervalMs > 3600000) throw new IllegalArgumentException("Keep-alive interval must be 0-3600000 ms");
            if (keepAliveMaxCount < 1 || keepAliveMaxCount > 10) throw new IllegalArgumentException("Keep-alive count must be 1-10");
            if (authType == AuthType.PASSWORD && (password == null || password.isEmpty())) throw new IllegalArgumentException("SSH password is required");
            if (authType == AuthType.PRIVATE_KEY && (privateKey == null || privateKey.length == 0)) throw new IllegalArgumentException("Private key is required");
            return new SshConfig(this);
        }
    }
}
