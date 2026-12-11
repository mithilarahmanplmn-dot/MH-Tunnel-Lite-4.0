
package com.mhtunnel.lite;

import android.content.Context;

import dalvik.system.DexFile;

import org.json.JSONObject;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Enumeration;

public final class LibXrayBridge {

    private static final int API_VERSION = 3;

    private LibXrayBridge() {
    }

    private static Method findInvoke(Context context)
            throws Exception {

        DexFile dex = new DexFile(
                context.getApplicationInfo().sourceDir);

        try {
            Enumeration<String> names = dex.entries();

            while (names.hasMoreElements()) {
                String name = names.nextElement();

                if (!name.endsWith(".LibXray")
                        && !name.equals("LibXray")) {
                    continue;
                }

                Class<?> type = Class.forName(
                        name, true, context.getClassLoader());

                for (Method method : type.getDeclaredMethods()) {
                    if (method.getName().equals("invoke")
                            && Modifier.isStatic(
                                    method.getModifiers())
                            && method.getParameterTypes().length == 1
                            && method.getParameterTypes()[0]
                                    == String.class
                            && method.getReturnType()
                                    == String.class) {

                        method.setAccessible(true);
                        return method;
                    }
                }
            }
        } finally {
            dex.close();
        }

        throw new IllegalStateException(
                "LibXray.invoke(String) was not found");
    }

    public static JSONObject invoke(
            Context context,
            String method,
            JSONObject payload) throws Exception {

        if (context == null || method == null) {
            throw new IllegalArgumentException(
                    "Context and method are required");
        }

        JSONObject request = new JSONObject();

        request.put("apiVersion", API_VERSION);
        request.put("method", method);

        if (payload != null) {
            request.put("payload", payload);
        }

        Method nativeInvoke = findInvoke(context);

        String responseText = (String) nativeInvoke.invoke(
                null, request.toString());

        if (responseText == null
                || responseText.trim().isEmpty()) {
            throw new IllegalStateException(
                    "Empty response from libXray");
        }

        JSONObject response = new JSONObject(responseText);

        if (!response.optBoolean("success", false)) {
            throw new IllegalStateException(
                    response.optString(
                            "error", "Unknown libXray error"));
        }

        return response;
    }

    public static void runXray(
            Context context,
            String xrayJson) throws Exception {

        if (xrayJson == null || xrayJson.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Xray JSON is required");
        }

        JSONObject payload = new JSONObject();
        payload.put("xrayJson", xrayJson);

        invoke(context, "runXray", payload);
    }

    public static void stopXray(Context context)
            throws Exception {

        invoke(context, "stopXray", null);
    }

    public static boolean isXrayRunning(Context context)
            throws Exception {

        JSONObject response = invoke(
                context, "getXrayState", null);

        JSONObject data = response.optJSONObject("data");

        return data != null
                && data.optBoolean("running", false);
    }
}
