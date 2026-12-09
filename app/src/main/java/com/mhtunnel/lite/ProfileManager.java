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

/** Stores profile metadata only; credentials are referenced by encrypted secretAlias. */
public final class ProfileManager {
    private static final String PREFS = "mh_tunnel_profiles_v1";
    private static final String KEY_PROFILES = "profiles";
    private static final String KEY_DEFAULT = "default_profile_id";
    private final SharedPreferences prefs;

    public ProfileManager(Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized List<ProfileEntry> getAll() {
        ArrayList<ProfileEntry> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_PROFILES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                try {
                    String id = o.getString("id");
                    result.add(new ProfileEntry(id, o.getString("name"),
                            o.getString("protocol"), o.getString("serverId"),
                            o.optString("secretAlias", ""),
                            id.equals(prefs.getString(KEY_DEFAULT, null))));
                } catch (Exception ignored) { }
            }
        } catch (JSONException ignored) { }
        return Collections.unmodifiableList(result);
    }

    public synchronized ProfileEntry add(String name, String protocol,
                                         String serverId, String secretAlias) {
        ProfileEntry entry = new ProfileEntry(UUID.randomUUID().toString(),
                name, protocol, serverId, secretAlias, false);
        ArrayList<ProfileEntry> all = new ArrayList<>(getAll());
        all.add(entry);
        save(all);
        if (prefs.getString(KEY_DEFAULT, null) == null)
            setDefault(entry.id);
        return entry;
    }

    public synchronized boolean update(ProfileEntry updated) {
        if (updated == null) throw new IllegalArgumentException("Profile is required");
        ArrayList<ProfileEntry> all = new ArrayList<>(getAll());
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

    public synchronized boolean setDefault(String id) {
        for (ProfileEntry entry : getAll()) {
            if (entry.id.equals(id)) {
                prefs.edit().putString(KEY_DEFAULT, id).apply();
                return true;
            }
        }
        return false;
    }

    public synchronized ProfileEntry getDefault() {
        String id = prefs.getString(KEY_DEFAULT, null);
        if (id == null) return null;
        for (ProfileEntry entry : getAll()) if (id.equals(entry.id)) return entry;
        return null;
    }

    public synchronized boolean delete(String id) {
        ArrayList<ProfileEntry> all = new ArrayList<>(getAll());
        boolean removed = false;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
                removed = true;
            }
        }
        if (removed) {
            save(all);
            if (id.equals(prefs.getString(KEY_DEFAULT, null))) {
                SharedPreferences.Editor editor = prefs.edit().remove(KEY_DEFAULT);
                if (!all.isEmpty()) editor.putString(KEY_DEFAULT, all.get(0).id);
                editor.apply();
            }
        }
        return removed;
    }

    private void save(List<ProfileEntry> entries) {
        JSONArray array = new JSONArray();
        for (ProfileEntry e : entries) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", e.id);
                o.put("name", e.name);
                o.put("protocol", e.protocol);
                o.put("serverId", e.serverId);
                o.put("secretAlias", e.secretAlias);
                array.put(o);
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        prefs.edit().putString(KEY_PROFILES, array.toString()).apply();
    }
}
