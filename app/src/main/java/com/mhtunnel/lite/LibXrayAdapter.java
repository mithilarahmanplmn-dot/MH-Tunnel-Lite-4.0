
package com.mhtunnel.lite;

import android.util.Log;

import libXray.LibXray;

import org.json.JSONObject;

public final class LibXrayAdapter implements XrayCoreAdapter {

    private static final String TAG = "LibXrayAdapter";
    private static final long API_VERSION = 3L;

    private volatile boolean running = false;

    private JSONObject invoke(
            String method,
            JSONObject payload
    ) throws Exception {

        JSONObject request = new JSONObject();

        request.put("apiVersion", API_VERSION);
        request.put("method", method);

        if (payload != null) {
            request.put("payload", payload);
        }

        String responseText =
                LibXray.invoke(request.toString());

        if (responseText == null ||
                responseText.trim().isEmpty()) {
            throw new IllegalStateException(
                    "LibXray returned an empty response"
            );
        }

        JSONObject response =
                new JSONObject(responseText);

        if (!response.optBoolean("success", false)) {
            throw new IllegalStateException(
                    response.optString(
                            "error",
                            "LibXray operation failed"
                    )
            );
        }

        return response;
    }

    @Override
    public Session start(
            XrayProfile profile,
            Callback callback
    ) throws Exception {

        if (profile == null) {
            throw new IllegalArgumentException(
                    "Xray profile is required"
            );
        }

        if (callback == null) {
            throw new IllegalArgumentException(
                    "Callback is required"
            );
        }

        throw new UnsupportedOperationException(
                "VPN TUN integration is not implemented yet. "
                + "Do not report this session as connected."
        );
    }

    public synchronized void startCore(
            String xrayJson
    ) throws Exception {

        if (xrayJson == null ||
                xrayJson.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Xray JSON is empty"
            );
        }

        JSONObject payload = new JSONObject();
        payload.put("xrayJson", xrayJson);

        invoke("runXray", payload);
        running = true;

        Log.i(TAG, "LibXray run request accepted");
    }

    public synchronized void stopCore()
            throws Exception {

        invoke("stopXray", null);
        running = false;

        Log.i(TAG, "LibXray stop request accepted");
    }

    public boolean isCoreRunning() {

        try {
            JSONObject response =
                    invoke("getXrayState", null);

            JSONObject data =
                    response.optJSONObject("data");

            return data != null &&
                    data.optBoolean("running", false);

        } catch (Exception error) {

            Log.e(TAG,
                    "Unable to read Xray state",
                    error);

            return false;
        }
    }

    public boolean wasStartRequested() {
        return running;
    }
}
