package com.qtas.vpn;

import android.util.Base64;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Import/validation only. This class never decrypts provider-specific Happ payloads. */
public final class ProfileParser {
    private ProfileParser() {}

    public static Profile parse(String raw) throws Exception {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Paste a profile link first.");
        if (s.length() > 65536) throw new IllegalArgumentException("Profile link is too long (maximum 64 KB).");

        String lower = s.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("happ://")) {
            String payload = s.substring("happ://".length()).trim();
            if (payload.isEmpty()) throw new IllegalArgumentException("Happ link has no payload.");
            // Happ crypt4 is provider-specific encrypted data. Preserve it without guessing.
            return new Profile("Happ encrypted profile", "Happ (encrypted)", s);
        }

        if (lower.startsWith("vmess://")) return parseVmess(s);

        URI u;
        try { u = URI.create(s); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Profile link is not a valid URI."); }
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(java.util.Locale.ROOT);
        if (!scheme.equals("vless") && !scheme.equals("trojan"))
            throw new IllegalArgumentException("Supported imports: VLESS, VMess, Trojan and Happ.");
        if (u.getHost() == null || u.getHost().isEmpty() || u.getPort() <= 0 || u.getPort() > 65535)
            throw new IllegalArgumentException(scheme.toUpperCase() + " link must include a valid server and port.");
        if (u.getUserInfo() == null || u.getUserInfo().isEmpty())
            throw new IllegalArgumentException(scheme.toUpperCase() + " link is missing its user/password field.");

        String label = u.getFragment();
        if (label == null || label.isEmpty()) label = scheme.toUpperCase() + " profile";
        else label = URLDecoder.decode(label, StandardCharsets.UTF_8.name());
        return new Profile(label, scheme.toUpperCase(), s);
    }

    private static Profile parseVmess(String s) throws Exception {
        String payload = s.substring("vmess://".length()).trim();
        if (payload.isEmpty()) throw new IllegalArgumentException("VMess link has no payload.");
        byte[] decoded;
        try {
            decoded = Base64.decode(padBase64(payload), Base64.DEFAULT);
        } catch (IllegalArgumentException standardError) {
            try {
                decoded = Base64.decode(padBase64(payload), Base64.URL_SAFE);
            } catch (IllegalArgumentException urlSafeError) {
                throw new IllegalArgumentException("VMess payload is not valid Base64.");
            }
        }
        JSONObject j;
        try { j = new JSONObject(new String(decoded, StandardCharsets.UTF_8)); }
        catch (Exception e) { throw new IllegalArgumentException("VMess payload is not valid JSON."); }
        String host = j.optString("add", "").trim();
        int port = j.optInt("port", 0);
        String id = j.optString("id", "").trim();
        if (host.isEmpty() || port < 1 || port > 65535 || id.isEmpty())
            throw new IllegalArgumentException("VMess profile must include address, valid port and UUID.");
        String name = j.optString("ps", "").trim();
        if (name.isEmpty()) name = host;
        return new Profile(name, "VMess", s);
    }

    private static String padBase64(String s) {
        int m = s.length() % 4;
        return m == 0 ? s : s + "====".substring(m);
    }
}
