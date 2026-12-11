package com.mhtunnel.lite;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class XrayConfigBuilder {

    private static final String PROXY_TAG = "mh-proxy";
    private static final String DIRECT_TAG = "mh-direct";
    private static final String BLOCK_TAG = "mh-block";

    private XrayConfigBuilder() {
    }

    public static String build(XrayProfile profile)
            throws JSONException {

        return buildJson(profile).toString(2);
    }

    public static JSONObject buildJson(XrayProfile profile)
            throws JSONException {

        validateProfile(profile);

        JSONObject root = new JSONObject();

        // Logging
        JSONObject log = new JSONObject();
        log.put("loglevel", "warning");
        root.put("log", log);

        // Outbounds
        JSONArray outbounds = new JSONArray();

        outbounds.put(buildProxyOutbound(profile));

        JSONObject direct = new JSONObject();
        direct.put("tag", DIRECT_TAG);
        direct.put("protocol", "freedom");
        direct.put("settings", new JSONObject());

        outbounds.put(direct);

        JSONObject block = new JSONObject();
        block.put("tag", BLOCK_TAG);
        block.put("protocol", "blackhole");
        block.put("settings", new JSONObject());

        outbounds.put(block);

        root.put("outbounds", outbounds);

        // Routing
        JSONObject routing = new JSONObject();
        routing.put("domainStrategy", "AsIs");

        JSONArray rules = new JSONArray();

        JSONObject defaultRule = new JSONObject();
        defaultRule.put("type", "field");
        defaultRule.put("outboundTag", PROXY_TAG);

        rules.put(defaultRule);

        routing.put("rules", rules);
        root.put("routing", routing);

        // No inbound is configured here.
        // Android TUN integration is handled separately.
        root.put("inbounds", new JSONArray());

        return root;
    }

    private static JSONObject buildProxyOutbound(
            XrayProfile profile
    ) throws JSONException {

        JSONObject outbound = new JSONObject();

        outbound.put("tag", PROXY_TAG);

        switch (profile.protocol) {
            case VLESS:
                outbound.put("protocol", "vless");
                outbound.put(
                        "settings",
                        buildVlessSettings(profile)
                );
                break;

            case VMESS:
                outbound.put("protocol", "vmess");
                outbound.put(
                        "settings",
                        buildVmessSettings(profile)
                );
                break;

            case TROJAN:
                outbound.put("protocol", "trojan");
                outbound.put(
                        "settings",
                        buildTrojanSettings(profile)
                );
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported protocol"
                );
        }

        outbound.put(
                "streamSettings",
                buildStreamSettings(profile)
        );

        return outbound;
    }

    private static JSONObject buildVlessSettings(
            XrayProfile profile
    ) throws JSONException {

        JSONObject settings = new JSONObject();
        JSONArray servers = new JSONArray();

        JSONObject server = new JSONObject();
        server.put("address", profile.server);
        server.put("port", profile.port);

        JSONArray users = new JSONArray();

        JSONObject user = new JSONObject();
        user.put("id", profile.userId);
        user.put("encryption", "none");

        users.put(user);
        server.put("users", users);

        servers.put(server);
        settings.put("vnext", servers);

        return settings;
    }

    private static JSONObject buildVmessSettings(
            XrayProfile profile
    ) throws JSONException {

        JSONObject settings = new JSONObject();
        JSONArray servers = new JSONArray();

        JSONObject server = new JSONObject();
        server.put("address", profile.server);
        server.put("port", profile.port);

        JSONArray users = new JSONArray();

        JSONObject user = new JSONObject();
        user.put("id", profile.userId);
        user.put("alterId", 0);
        user.put("security", profile.security);

        users.put(user);

        server.put("users", users);
        servers.put(server);

        settings.put("vnext", servers);

        return settings;
    }

    private static JSONObject buildTrojanSettings(
            XrayProfile profile
    ) throws JSONException {

        JSONObject settings = new JSONObject();
        JSONArray servers = new JSONArray();

        JSONObject server = new JSONObject();

        server.put("address", profile.server);
        server.put("port", profile.port);
        server.put("password", profile.password);

        servers.put(server);
        settings.put("servers", servers);

        return settings;
    }

    private static JSONObject buildStreamSettings(
            XrayProfile profile
    ) throws JSONException {

        JSONObject stream = new JSONObject();

        String network;

        switch (profile.network) {
            case TCP:
                network = "tcp";
                break;

            case WS:
                network = "ws";
                break;

            case GRPC:
                network = "grpc";
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported network"
                );
        }

        stream.put("network", network);

        stream.put(
                "security",
                profile.tls ? "tls" : "none"
        );

        if (profile.tls) {
            JSONObject tlsSettings = new JSONObject();

            String serverName =
                    isBlank(profile.sni)
                            ? profile.server
                            : profile.sni;

            tlsSettings.put("serverName", serverName);
            tlsSettings.put("allowInsecure", false);

            if (!isBlank(profile.fingerprint)) {
                tlsSettings.put(
                        "fingerprint",
                        profile.fingerprint
                );
            }

            stream.put("tlsSettings", tlsSettings);
        }

        if (profile.network == XrayProfile.Network.WS) {

            JSONObject wsSettings = new JSONObject();

            wsSettings.put(
                    "path",
                    profile.pathOrService
            );

            JSONObject headers = new JSONObject();

            if (!isBlank(profile.hostHeader)) {
                headers.put("Host", profile.hostHeader);
            }

            wsSettings.put("headers", headers);

            stream.put("wsSettings", wsSettings);
        }

        if (profile.network == XrayProfile.Network.GRPC) {

            JSONObject grpcSettings = new JSONObject();

            grpcSettings.put(
                    "serviceName",
                    profile.pathOrService
            );

            grpcSettings.put("multiMode", false);

            if (!isBlank(profile.hostHeader)) {
                grpcSettings.put(
                        "authority",
                        profile.hostHeader
                );
            }

            stream.put("grpcSettings", grpcSettings);
        }

        return stream;
    }

    private static void validateProfile(
            XrayProfile profile
    ) {

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Xray profile is required"
            );
        }

        if (isBlank(profile.server)) {
            throw new IllegalArgumentException(
                    "Server address is required"
            );
        }

        if (profile.server.length() > 253
                || containsLineBreak(profile.server)
                || containsWhitespace(profile.server)) {
            throw new IllegalArgumentException(
                    "Invalid server address"
            );
        }

        if (profile.port < 1 || profile.port > 65535) {
            throw new IllegalArgumentException(
                    "Invalid server port"
            );
        }

        if (profile.protocol == null) {
            throw new IllegalArgumentException(
                    "Protocol is required"
            );
        }

        if (profile.network == null) {
            throw new IllegalArgumentException(
                    "Network is required"
            );
        }

        if (profile.protocol == XrayProfile.Protocol.TROJAN) {

            if (isBlank(profile.password)) {
                throw new IllegalArgumentException(
                        "Trojan password is required"
                );
            }

        } else {

            if (isBlank(profile.userId)) {
                throw new IllegalArgumentException(
                        "UUID is required"
                );
            }
        }

        if (profile.protocol == XrayProfile.Protocol.VMESS) {

            String security = profile.security;

            if (!"auto".equals(security)
                    && !"none".equals(security)
                    && !"aes-128-gcm".equals(security)
                    && !"chacha20-poly1305".equals(security)) {

                throw new IllegalArgumentException(
                        "Unsupported VMess security"
                );
            }
        }

        if (profile.network != XrayProfile.Network.TCP
                && isBlank(profile.pathOrService)) {

            throw new IllegalArgumentException(
                    "WebSocket path or gRPC service is required"
            );
        }

        if (profile.pathOrService != null
                && (profile.pathOrService.length() > 1024
                || containsLineBreak(profile.pathOrService))) {

            throw new IllegalArgumentException(
                    "Invalid path or service name"
            );
        }

        if (profile.hostHeader != null
                && (profile.hostHeader.length() > 253
                || containsLineBreak(profile.hostHeader))) {

            throw new IllegalArgumentException(
                    "Invalid Host header"
            );
        }

        if (profile.sni != null
                && (profile.sni.length() > 253
                || containsLineBreak(profile.sni))) {

            throw new IllegalArgumentException(
                    "Invalid SNI"
            );
        }

        if (profile.fingerprint != null
                && (profile.fingerprint.length() > 64
                || containsLineBreak(profile.fingerprint))) {

            throw new IllegalArgumentException(
                    "Invalid TLS fingerprint"
            );
        }

        if (profile.connectTimeoutMs < 1000
                || profile.connectTimeoutMs > 120000) {

            throw new IllegalArgumentException(
                    "Invalid connection timeout"
            );
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean containsLineBreak(String value) {
        return value != null
                && (value.contains("\n")
                || value.contains("\r"));
    }

    private static boolean containsWhitespace(String value) {
        if (value == null) {
            return false;
        }

        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return true;
            }
        }

        return false;
    }
}
