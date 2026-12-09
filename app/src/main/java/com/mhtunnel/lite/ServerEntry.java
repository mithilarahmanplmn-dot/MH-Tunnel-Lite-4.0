package com.mhtunnel.lite;

/** Non-secret server metadata. Never put passwords, private keys or UUID secrets here. */
public final class ServerEntry {
    public final String id;
    public final String name;
    public final String host;
    public final int port;
    public final String protocol;
    public final String region;
    public final boolean enabled;

    public ServerEntry(String id, String name, String host, int port,
                       String protocol, String region, boolean enabled) {
        this.id = require(id, "id");
        this.name = require(name, "name");
        this.host = require(host, "host");
        this.port = port;
        this.protocol = require(protocol, "protocol");
        this.region = region == null ? "" : region;
        this.enabled = enabled;
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Server port must be 1-65535");
        if (host.length() > 253 || host.indexOf(' ') >= 0 ||
                host.indexOf('\r') >= 0 || host.indexOf('\n') >= 0)
            throw new IllegalArgumentException("Invalid server host");
        if (name.length() > 80 || protocol.length() > 24 || region.length() > 64)
            throw new IllegalArgumentException("Server metadata is too long");
    }

    private static String require(String value, String field) {
        if (value == null || value.trim().isEmpty())
            throw new IllegalArgumentException(field + " is required");
        return value.trim();
    }
}
