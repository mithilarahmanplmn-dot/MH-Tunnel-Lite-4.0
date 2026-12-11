package com.mhtunnel.lite;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class XrayConfigValidator {

    private static final String PROXY_TAG = "mh-proxy";
    private static final String DIRECT_TAG = "mh-direct";
    private static final String BLOCK_TAG = "mh-block";

    private XrayConfigValidator() {
    }

    public static void validate(
            String json,
            XrayProfile profile
    ) throws JSONException {

        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Xray configuration is empty"
            );
        }

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Xray profile is required"
            );
        }

        JSONObject root = new JSONObject(json);

        validateLog(root);
        validateOutbounds(root, profile);
        validateRouting(root);
        validateInboundPlaceholder(root);
    }

    private static void validateLog(
            JSONObject root
    ) throws JSONException {

        JSONObject log = root.getJSONObject("log");

        String level = log.getString("loglevel");

        if (!"warning".equals(level)) {
            throw new IllegalArgumentException(
                    "Invalid Xray log level"
            );
        }
    }

    private static void validateOutbounds(
            JSONObject root,
            XrayProfile profile
    ) throws JSONException {

        JSONArray outbounds =
                root.getJSONArray("outbounds");

        JSONObject proxy = findOutbound(
                outbounds,
                PROXY_TAG
        );

        JSONObject direct = findOutbound(
                outbounds,
                DIRECT_TAG
        );

        JSONObject block = findOutbound(
                outbounds,
                BLOCK_TAG
        );

        if (proxy == null || direct == null || block == null) {
            throw new IllegalArgumentException(
                    "Required outbound is missing"
            );
        }

        String expectedProtocol;

        switch (profile.protocol) {
            case VLESS:
                expectedProtocol = "vless";
                break;

            case VMESS:
                expectedProtocol = "vmess";
                break;

            case TROJAN:
                expectedProtocol = "trojan";
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported protocol"
                );
        }

        if (!expectedProtocol.equals(
                proxy.getString("protocol"))) {

            throw new IllegalArgumentException(
                    "Proxy protocol mismatch"
            );
        }

        validateServerSettings(proxy, profile);
        validateStreamSettings(proxy, profile);

        if (!"freedom".equals(
                direct.getString("protocol"))) {

            throw new IllegalArgumentException(
                    "Invalid direct outbound"
            );
        }

        if (!"blackhole".equals(
                block.getString("protocol"))) {

            throw new IllegalArgumentException(
                    "Invalid block outbound"
            );
        }
    }

    private static void validateServerSettings(
            JSONObject proxy,
            XrayProfile profile
    ) throws JSONException {

        JSONObject settings =
                proxy.getJSONObject("settings");

        JSONObject server;

        if (profile.protocol == XrayProfile.Protocol.TROJAN) {

            JSONArray servers =
                    settings.getJSONArray("servers");

            if (servers.length() != 1) {
                throw new IllegalArgumentException(
                        "Invalid Trojan server count"
                );
            }

            server = servers.getJSONObject(0);

            if (!profile.password.equals(
                    server.getString("password"))) {

                throw new IllegalArgumentException(
                        "Trojan password mismatch"
                );
            }

        } else {

            JSONArray servers =
                    settings.getJSONArray("vnext");

            if (servers.length() != 1) {
                throw new IllegalArgumentException(
                        "Invalid proxy server count"
                );
            }

            server = servers.getJSONObject(0);

            JSONArray users =
                    server.getJSONArray("users");

            if (users.length() != 1) {
                throw new IllegalArgumentException(
                        "Invalid proxy user count"
                );
            }

            JSONObject user = users.getJSONObject(0);

            if (!profile.userId.equals(
                    user.getString("id"))) {

                throw new IllegalArgumentException(
                        "Proxy user ID mismatch"
                );
            }

            if (profile.protocol == XrayProfile.Protocol.VLESS
                    && !"none".equals(
                    user.getString("encryption"))) {

                throw new IllegalArgumentException(
                        "Invalid VLESS encryption"
                );
            }

            if (profile.protocol == XrayProfile.Protocol.VMESS
                    && !profile.security.equals(
                    user.getString("security"))) {

                throw new IllegalArgumentException(
                        "VMess security mismatch"
                );
            }
        }

        if (!profile.server.equals(
                server.getString("address"))) {

            throw new IllegalArgumentException(
                    "Server address mismatch"
            );
        }

        if (profile.port != server.getInt("port")) {
            throw new IllegalArgumentException(
                    "Server port mismatch"
            );
        }
    }

    private static void validateStreamSettings(
            JSONObject proxy,
            XrayProfile profile
    ) throws JSONException {

        JSONObject stream =
                proxy.getJSONObject("streamSettings");

        String expectedNetwork;

        switch (profile.network) {
            case TCP:
                expectedNetwork = "tcp";
                break;

            case WS:
                expectedNetwork = "ws";
                break;

            case GRPC:
                expectedNetwork = "grpc";
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported network"
                );
        }

        if (!expectedNetwork.equals(
                stream.getString("network"))) {

            throw new IllegalArgumentException(
                    "Network mismatch"
            );
        }

        String expectedSecurity =
                profile.tls ? "tls" : "none";

        if (!expectedSecurity.equals(
                stream.getString("security"))) {

            throw new IllegalArgumentException(
                    "TLS security mismatch"
            );
        }

        if (profile.tls) {

            JSONObject tls =
                    stream.getJSONObject("tlsSettings");

            if (tls.getBoolean("allowInsecure")) {
                throw new IllegalArgumentException(
                        "Insecure TLS is not allowed"
                );
            }

            String expectedSni =
                    isBlank(profile.sni)
                            ? profile.server
                            : profile.sni;

            if (!expectedSni.equals(
                    tls.getString("serverName"))) {

                throw new IllegalArgumentException(
                        "TLS SNI mismatch"
                );
            }
        }

        if (profile.network == XrayProfile.Network.WS) {

            JSONObject ws =
                    stream.getJSONObject("wsSettings");

            if (!profile.pathOrService.equals(
                    ws.getString("path"))) {

                throw new IllegalArgumentException(
                        "WebSocket path mismatch"
                );
            }
        }

        if (profile.network == XrayProfile.Network.GRPC) {

            JSONObject grpc =
                    stream.getJSONObject("grpcSettings");

            if (!profile.pathOrService.equals(
                    grpc.getString("serviceName"))) {

                throw new IllegalArgumentException(
                        "gRPC service name mismatch"
                );
            }
        }
    }

    private static void validateRouting(
            JSONObject root
    ) throws JSONException {

        JSONObject routing =
                root.getJSONObject("routing");

        JSONArray rules =
                routing.getJSONArray("rules");

        boolean proxyRouteFound = false;

        for (int i = 0; i < rules.length(); i++) {

            JSONObject rule = rules.getJSONObject(i);

            if ("mh-proxy".equals(
                    rule.optString("outboundTag"))) {

                proxyRouteFound = true;
                break;
            }
        }

        if (!proxyRouteFound) {
            throw new IllegalArgumentException(
                    "Proxy routing rule is missing"
            );
        }
    }

    private static void validateInboundPlaceholder(
            JSONObject root
    ) throws JSONException {

        if (!root.has("inbounds")) {
            throw new IllegalArgumentException(
                    "Inbound configuration is missing"
            );
        }

        JSONArray inbounds =
                root.getJSONArray("inbounds");

        // TUN inbound will be added during
        // the Android VPN integration stage.
        if (inbounds.length() != 0) {
            throw new IllegalArgumentException(
                    "Unexpected inbound configuration"
            );
        }
    }

    private static JSONObject findOutbound(
            JSONArray outbounds,
            String tag
    ) throws JSONException {

        for (int i = 0; i < outbounds.length(); i++) {

            JSONObject outbound =
                    outbounds.getJSONObject(i);

            if (tag.equals(outbound.optString("tag"))) {
                return outbound;
            }
        }

        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
