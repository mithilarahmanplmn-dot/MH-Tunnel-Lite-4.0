package com.mhtunnel.lite;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Stores non-secret server metadata locally. Secrets belong in Keystore-backed storage. */
public final class ServerManager {
    private static final String PREFS = "mh_tunnel_servers_v1";
    private static final String KEY_SERVERS = "servers";
    private static final String KEY_SELECTED = "selected_server_id";
    private final SharedPreferences prefs;

    public ServerManager(Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized List<ServerEntry> getAll() {
        String raw = prefs.getString(KEY_SERVERS, "[]");
        ArrayList<ServerEntry> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                try {
                    result.add(new ServerEntry(
                            o.getString("id"), o.getString("name"), o.getString("host"),
                            o.getInt("port"), o.getString("protocol"),
                            o.optString("region", ""), o.optBoolean("enabled", true)));
                } catch (Exception ignored) {
                    // Skip malformed individual entries; preserve valid records.
                }
            }
        } catch (JSONException ignored) { }
        return Collections.unmodifiableList(result);
    }

    public synchronized ServerEntry add(String name, String host, int port,
                                         String protocol, String region) {
        ServerEntry entry = new ServerEntry(UUID.randomUUID().toString(),
                name, host, port, protocol, region, true);
        ArrayList<ServerEntry> all = new ArrayList<>(getAll());
        all.add(entry);
        save(all);
        if (prefs.getString(KEY_SELECTED, null) == null)
            prefs.edit().putString(KEY_SELECTED, entry.id).apply();
        return entry;
    }

    public synchronized boolean update(ServerEntry updated) {
        if (updated == null) throw new IllegalArgumentException("Server is required");
        ArrayList<ServerEntry> all = new ArrayList<>(getAll());
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(updated.id)) {
                all.set(i, updated);
                found = true;
                break;
            }
        }
        if (found) save(all);
        return found;
    }

    public synchronized boolean select(String id) {
        for (ServerEntry entry : getAll()) {
            if (entry.id.equals(id) && entry.enabled) {
                prefs.edit().putString(KEY_SELECTED, id).apply();
                return true;
            }
        }
        return false;
    }

    public synchronized ServerEntry getSelected() {
        String id = prefs.getString(KEY_SELECTED, null);
        if (id == null) return null;
        for (ServerEntry entry : getAll()) if (id.equals(entry.id)) return entry;
        return null;
    }

    public synchronized boolean delete(String id) {
        ArrayList<ServerEntry> all = new ArrayList<>(getAll());
        boolean removed = false;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
                removed = true;
            }
        }
        if (removed) {
            save(all);
            if (id.equals(prefs.getString(KEY_SELECTED, null))) {
                SharedPreferences.Editor editor = prefs.edit().remove(KEY_SELECTED);
                if (!all.isEmpty()) editor.putString(KEY_SELECTED, all.get(0).id);
                editor.apply();
            }
        }
        return removed;
    }

    private void save(List<ServerEntry> entries) {
        JSONArray array = new JSONArray();
        for (ServerEntry e : entries) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", e.id);
                o.put("name", e.name);
                o.put("host", e.host);
                o.put("port", e.port);
                o.put("protocol", e.protocol);
                o.put("region", e.region);
                o.put("enabled", e.enabled);
                array.put(o);
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        prefs.edit().putString(KEY_SERVERS, array.toString()).apply();
    }
}
