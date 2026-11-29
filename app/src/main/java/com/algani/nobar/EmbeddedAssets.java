package com.algani.nobar;

import java.util.HashMap;
import java.util.Map;

// Generated at build time from the wrapped site's HTML/CSS/JS. Each
// file's bytes are stored base64-encoded as a compiled string constant
// (part of classes.dex), not as a loose file under assets/.
// MainActivity's shouldInterceptRequest override (see EMBED_HOST) decodes
// these on demand to feed the WebView, in place of the OS resolving
// file:///android_asset/ requests against a real assets/ folder.
// Additionally AES-encrypted -- see AssetCrypto -- so the decoded bytes
// aren't the real file content until AssetCrypto.decrypt() runs on them.
public final class EmbeddedAssets {
    // Joins base64 chunks at class-init time. Deliberately NOT string
    // concatenation on the call site (see the comment above each F<n>
    // field) -- a method call is not a compile-time constant expression,
    // so javac can't fold these chunks back into one oversized constant.
    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) sb.append(p);
        return sb.toString();
    }

    private static final String F0 = join(
            "VZ4WkyPKPKMcjq50GaNaHU/zy6Wg6aAlocvQO37HzIgsXZCVfNDb3vSsjMs9Orxn7oWZ79wmvdELOUEg0FUXXSdXLVu9P1+dtBR8I0FfyESsfa3YjMlS/QOFz+l7VEUmQpMXxGeMrSLdrzzNZAtvjJ79AZ5ycZ9SvNKHQPSgCiLbiFdapwMG8/xIwVi9cmCPenmZWydmNmGRRzJ4M9qDEN827kRQ75jy0GY4PCV/GNodkDXOQJ4fAFWcVwlkOdbEEgJ3b9n9RKlawPVccYtk2Ob/cIIYDUSGjmeQdFaOiO4ve88QWISa81PdnPo4CMhtp/z23+1xUJ1QHo/pFoTaTWKR/+UjTzhrOhe/Oi3ZZkPR9Cc1XEvOslg6C8moi2iXoqWoRvJn+Trx4TwXxtf16QNcOeMM+1NAklk83fjzZOs=");

    private static final Map<String, String> MAP = new HashMap<>();
    static {
        MAP.put("index.html", F0);
    }

    // rel: path as it would have appeared under assets/, e.g. "index.html"
    // or "css/style.css". Returns null if nothing was embedded at that path.
    public static byte[] get(String rel) {
        String b64 = MAP.get(rel);
        if (b64 == null) return null;
        byte[] raw = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
        return AssetCrypto.decrypt(raw);
    }

    private EmbeddedAssets() {}
}
