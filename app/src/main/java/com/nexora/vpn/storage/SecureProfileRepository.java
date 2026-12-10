package com.nexora.vpn.storage;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.util.NexoraLogger;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SecureProfileRepository {
    private static final String FILE_NAME = "nexora_secure_profiles";
    private static final String KEY_PROFILES = "profiles_json";
    private static final String KEY_ACTIVE_ID = "active_profile_id";
    private static final String KEY_PRIMARY_DNS = "primary_dns";
    private static final String KEY_SECONDARY_DNS = "secondary_dns";
    private static final String KEY_IPV6_ENABLED = "ipv6_enabled";
    private static final String KEY_AUTO_RECONNECT = "auto_reconnect";
    private static final String KEY_SELECTIVE_CIDRS = "selective_cidrs";
    private static final String KEY_BYPASS_PACKAGES = "bypass_packages";

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public SecureProfileRepository(Context context) {
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            this.prefs = EncryptedSharedPreferences.create(
                    context,
                    FILE_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            throw new IllegalStateException("Android Keystore EncryptedSharedPreferences initialization failed", e);
        }
    }

    public synchronized List<VpnProfile> getAllProfiles() {
        String json = prefs.getString(KEY_PROFILES, "[]");
        Type type = new TypeToken<List<VpnProfile>>() {}.getType();
        List<VpnProfile> list = gson.fromJson(json, type);
        return list != null ? list : new ArrayList<>();
    }

    public synchronized void saveProfile(VpnProfile profile) {
        List<VpnProfile> all = getAllProfiles();
        boolean updated = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(profile.getId())) {
                all.set(i, profile);
                updated = true;
                break;
            }
        }
        if (!updated) {
            all.add(profile);
        }
        prefs.edit().putString(KEY_PROFILES, gson.toJson(all)).apply();
        if (getActiveProfileId() == null) {
            setActiveProfileId(profile.getId());
        }
        NexoraLogger.log("Saved profile '" + profile.getName() + "' (" + profile.getProtocol().getDisplayName() + ")");
    }

    public synchronized void deleteProfile(String profileId) {
        List<VpnProfile> all = getAllProfiles();
        all.removeIf(p -> p.getId().equals(profileId));
        prefs.edit().putString(KEY_PROFILES, gson.toJson(all)).apply();
        if (profileId.equals(getActiveProfileId())) {
            setActiveProfileId(all.isEmpty() ? null : all.get(0).getId());
        }
    }

    public synchronized VpnProfile getActiveProfile() {
        String id = getActiveProfileId();
        if (id == null) return null;
        for (VpnProfile p : getAllProfiles()) {
            if (p.getId().equals(id)) return p;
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
        return prefs.getString(KEY_PRIMARY_DNS, "1.1.1.1");
    }

    public String getSecondaryDns() {
        return prefs.getString(KEY_SECONDARY_DNS, "2606:4700:4700::1111");
    }

    public boolean isIpv6Enabled() {
        return prefs.getBoolean(KEY_IPV6_ENABLED, true);
    }

    public boolean isAutoReconnectEnabled() {
        return prefs.getBoolean(KEY_AUTO_RECONNECT, true);
    }

    public String getSelectiveCidrs() {
        return prefs.getString(KEY_SELECTIVE_CIDRS, "");
    }

    public void saveNetworkSettings(String dns1, String dns2, boolean ipv6, boolean autoReconnect, String cidrs) {
        prefs.edit()
                .putString(KEY_PRIMARY_DNS, dns1.trim())
                .putString(KEY_SECONDARY_DNS, dns2.trim())
                .putBoolean(KEY_IPV6_ENABLED, ipv6)
                .putBoolean(KEY_AUTO_RECONNECT, autoReconnect)
                .putString(KEY_SELECTIVE_CIDRS, cidrs.trim())
                .apply();
    }

    public Set<String> getBypassPackages() {
        return new HashSet<>(prefs.getStringSet(KEY_BYPASS_PACKAGES, new HashSet<>()));
    }

    public void setBypassPackages(Set<String> packages) {
        prefs.edit().putStringSet(KEY_BYPASS_PACKAGES, new HashSet<>(packages)).apply();
    }
}
