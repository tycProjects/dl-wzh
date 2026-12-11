package com.nexora.vpn.storage;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.util.SafeLogger;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stores VPN profiles, private keys, and proxy credentials in AES256-GCM EncryptedSharedPreferences.
 */
public class SecureProfileRepository {
    private static final String PREF_FILE = "nexora_secure_vault";
    private static final String KEY_PROFILES = "profiles_json";
    private static final String KEY_ACTIVE_ID = "active_profile_id";
    private static final String KEY_DNS_PRIMARY = "dns_primary";
    private static final String KEY_DNS_SECONDARY = "dns_secondary";
    private static final String KEY_CUSTOM_ROUTES = "custom_routes";
    private static final String KEY_IPV6_ENABLED = "ipv6_enabled";
    private static final String KEY_AUTO_RECONNECT = "auto_reconnect";
    private static final String KEY_BYPASS_APPS = "bypass_apps";

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public SecureProfileRepository(Context context) {
        SharedPreferences tempPrefs;
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            tempPrefs = EncryptedSharedPreferences.create(
                    context,
                    PREF_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            SafeLogger.error("SecureVault", "Fallback to private SharedPreferences due to keystore error: " + e.getMessage());
            tempPrefs = context.getSharedPreferences(PREF_FILE + "_fallback", Context.MODE_PRIVATE);
        }
        this.prefs = tempPrefs;
    }

    public List<VpnProfile> getAllProfiles() {
        String json = prefs.getString(KEY_PROFILES, null);
        if (json == null) return new ArrayList<>();
        Type listType = new TypeToken<ArrayList<VpnProfile>>() {}.getType();
        List<VpnProfile> list = gson.fromJson(json, listType);
        return list != null ? list : new ArrayList<>();
    }

    public void saveProfile(VpnProfile profile) {
        List<VpnProfile> list = getAllProfiles();
        boolean updated = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(profile.getId())) {
                list.set(i, profile);
                updated = true;
                break;
            }
        }
        if (!updated) {
            list.add(profile);
        }
        prefs.edit().putString(KEY_PROFILES, gson.toJson(list)).apply();
        if (getActiveProfileId() == null) {
            setActiveProfileId(profile.getId());
        }
    }

    public void deleteProfile(String profileId) {
        List<VpnProfile> list = getAllProfiles();
        list.removeIf(p -> p.getId().equals(profileId));
        prefs.edit().putString(KEY_PROFILES, gson.toJson(list)).apply();
        if (profileId.equals(getActiveProfileId())) {
            setActiveProfileId(list.isEmpty() ? null : list.get(0).getId());
        }
    }

    public VpnProfile getActiveProfile() {
        String activeId = getActiveProfileId();
        if (activeId == null) return null;
        for (VpnProfile p : getAllProfiles()) {
            if (p.getId().equals(activeId)) return p;
        }
        return null;
    }

    public String getActiveProfileId() {
        return prefs.getString(KEY_ACTIVE_ID, null);
    }

    public void setActiveProfileId(String id) {
        prefs.edit().putString(KEY_ACTIVE_ID, id).apply();
    }

    public String getPrimaryDns() {
        return prefs.getString(KEY_DNS_PRIMARY, "1.1.1.1");
    }

    public void setPrimaryDns(String dns) {
        prefs.edit().putString(KEY_DNS_PRIMARY, dns).apply();
    }

    public String getSecondaryDns() {
        return prefs.getString(KEY_DNS_SECONDARY, "9.9.9.9");
    }

    public void setSecondaryDns(String dns) {
        prefs.edit().putString(KEY_DNS_SECONDARY, dns).apply();
    }

    public String getCustomRoutes() {
        return prefs.getString(KEY_CUSTOM_ROUTES, "");
    }

    public void setCustomRoutes(String routes) {
        prefs.edit().putString(KEY_CUSTOM_ROUTES, routes).apply();
    }

    public boolean isIpv6Enabled() {
        return prefs.getBoolean(KEY_IPV6_ENABLED, true);
    }

    public void setIpv6Enabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_IPV6_ENABLED, enabled).apply();
    }

    public boolean isAutoReconnectEnabled() {
        return prefs.getBoolean(KEY_AUTO_RECONNECT, true);
    }

    public void setAutoReconnectEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_RECONNECT, enabled).apply();
    }

    public Set<String> getBypassApps() {
        return new HashSet<>(prefs.getStringSet(KEY_BYPASS_APPS, new HashSet<>()));
    }

    public void setBypassApps(Set<String> packages) {
        prefs.edit().putStringSet(KEY_BYPASS_APPS, packages).apply();
    }
}
