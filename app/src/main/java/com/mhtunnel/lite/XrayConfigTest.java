package com.mhtunnel.lite;

import org.json.JSONArray;
import org.json.JSONObject;

public final class XrayConfigTest {

    private static final String TEST_UUID =
            "123e4567-e89b-12d3-a456-426614174000";

    private XrayConfigTest() {
    }

    /**
     * Runs 18 configuration-generation checks:
     * 3 protocols x 3 networks x 2 TLS states.
     *
     * Throws an exception immediately if any check fails.
     */
    public static String runAll() throws Exception {

        int passed = 0;

        for (XrayProfile.Protocol protocol :
                XrayProfile.Protocol.values()) {

            for (XrayProfile.Network network :
                    XrayProfile.Network.values()) {

                for (boolean tls : new boolean[]{false, true}) {

                    XrayProfile profile =
                            createProfile(protocol, network, tls);

                    String json = XrayConfigBuilder.build(profile);

                    XrayConfigValidator.validate(json, profile);

                    JSONObject root = new JSONObject(json);

                    verifyOutbound(root, protocol);
                    verifyNetwork(root, network);
                    verifyTls(root, tls);
                    verifyInboundPlaceholder(root);

                    passed++;
                }
            }
        }

        if (passed != 18) {
            throw new IllegalStateException(
                    "Expected 18 tests but completed " + passed
            );
        }

        return "PASS: " + passed
                + "/18 Xray configuration checks passed";
    }

    private static XrayProfile createProfile(
            XrayProfile.Protocol protocol,
            XrayProfile.Network network,
            boolean tls
    ) {

        XrayProfile.Builder builder =
                new XrayProfile.Builder()
                        .name("MH Tunnel Test")
                        .protocol(protocol)
                        .server("example.com")
                        .port(443)
                        .network(network)
                        .tls(tls)
                        .sni("example.com")
                        .fingerprint("chrome")
                        .connectTimeoutMs(15000)
                        .hostHeader("example.com");

        if (protocol == XrayProfile.Protocol.TROJAN) {
            builder.password("test-password-only");
        } else {
            builder.userId(TEST_UUID);
        }

        if (protocol == XrayProfile.Protocol.VMESS) {
            builder.security("auto");
        }

        if (network == XrayProfile.Network.WS) {
            builder.pathOrService("/mh-test");
        } else if (network == XrayProfile.Network.GRPC) {
            builder.pathOrService("mh-test-service");
        }

        return builder.build();
    }

    private static void verifyOutbound(
            JSONObject root,
            XrayProfile.Protocol protocol
    ) throws Exception {

        JSONArray outbounds =
                root.getJSONArray("outbounds");

        JSONObject proxy = null;

        for (int i = 0; i < outbounds.length(); i++) {

            JSONObject item = outbounds.getJSONObject(i);

            if ("mh-proxy".equals(item.optString("tag"))) {
                proxy = item;
                break;
            }
        }

        if (proxy == null) {
            throw new IllegalStateException(
                    "Proxy outbound is missing"
            );
        }

        String expected;

        switch (protocol) {
            case VLESS:
                expected = "vless";
                break;

            case VMESS:
                expected = "vmess";
                break;

            case TROJAN:
                expected = "trojan";
                break;

            default:
                throw new IllegalStateException(
                        "Unknown protocol"
                );
        }

        if (!expected.equals(proxy.getString("protocol"))) {
            throw new IllegalStateException(
                    "Incorrect outbound protocol: " + expected
            );
        }
    }

    private static void verifyNetwork(
            JSONObject root,
            XrayProfile.Network network
    ) throws Exception {

        JSONObject proxy =
                findProxy(root);

        JSONObject stream =
                proxy.getJSONObject("streamSettings");

        String expected;

        switch (network) {
            case TCP:
                expected = "tcp";
                break;

            case WS:
                expected = "ws";
                break;

            case GRPC:
                expected = "grpc";
                break;

            default:
                throw new IllegalStateException(
                        "Unknown network"
                );
        }

        if (!expected.equals(stream.getString("network"))) {
            throw new IllegalStateException(
                    "Incorrect network: " + expected
            );
        }
    }

    private static void verifyTls(
            JSONObject root,
            boolean enabled
    ) throws Exception {

        JSONObject stream =
                findProxy(root).getJSONObject("streamSettings");

        String expected = enabled ? "tls" : "none";

        if (!expected.equals(stream.getString("security"))) {
            throw new IllegalStateException(
                    "Incorrect TLS setting"
            );
        }

        if (enabled) {

            JSONObject tlsSettings =
                    stream.getJSONObject("tlsSettings");

            if (tlsSettings.getBoolean("allowInsecure")) {
                throw new IllegalStateException(
                        "TLS insecure mode must remain disabled"
                );
            }

            if (!"example.com".equals(
                    tlsSettings.getString("serverName"))) {

                throw new IllegalStateException(
                        "Incorrect TLS server name"
                );
            }
        }
    }

    private static void verifyInboundPlaceholder(
            JSONObject root
    ) throws Exception {

        JSONArray inbounds =
                root.getJSONArray("inbounds");

        /*
         * This test deliberately confirms the current
         * builder's empty inbound placeholder.
         *
         * It does NOT prove Android TUN integration.
         */
        if (inbounds.length() != 0) {
            throw new IllegalStateException(
                    "Unexpected inbound configuration"
            );
        }
    }

    private static JSONObject findProxy(
            JSONObject root
    ) throws Exception {

        JSONArray outbounds =
                root.getJSONArray("outbounds");

        for (int i = 0; i < outbounds.length(); i++) {

            JSONObject item = outbounds.getJSONObject(i);

            if ("mh-proxy".equals(item.optString("tag"))) {
                return item;
            }
        }

        throw new IllegalStateException(
                "Proxy outbound not found"
        );
    }
}
