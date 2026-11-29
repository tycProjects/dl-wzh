package com.generated.filemanagerbycosmic;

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
            UrlObfuscator.decode(new int[] { 77, 7, 47, 228, 195, 169, 141, 127, 73, 2, 45, 240, 146, 139, 148, 109, 83, 112, 50, 12, 236, 246, 188, 190, 70, 101, 22, 64, 252, 198, 129, 185, 92, 105, 20, 57, 250, 159, 170, 208, 80, 80, 4, 15, 196, 208, 146, 145, 178, 40, 123, 21, 47, 237, 239, 130, 128, 100, 80, 61, 16, 193, 251, 168, 160, 124, 20, 62, 61, 233, 231, 158, 179, 78, 75, 48, 43, 200, 149, 142, 184, 177, 110, 125, 23, 32, 246, 194, 161, 193, 97, 108, 26, 57, 242, 135, 185, 184, 87, 127, 51, 43, 186, 236, 173, 156, 112, 110, 113, 48, 204, 236, 222, 170, 156, 116, 92, 16, 24, 192, 222, 161, 188, 87, 87, 37, 52, 167, 220, 157, 194, 123, 103, 47, 12, 209, 211, 183, 177, 71, 118, 52, 13, 176, 214, 216, 171, 169, 98, 114, 111, 72, 212, 244, 227, 150, 86, 120, 99, 42, 234, 202, 244, 164, 83, 100, 35, 93, 181, 211, 144, 143, 49, 80, 34, 83, 71, 167, 229, 148, 159, 92, 117, 106, 31, 240, 133, 133, 198, 116, 87, 29, 41, 233, 212, 150, 189, 63, 81, 33, 55, 254, 226, 189, 147, 113, 118, 34, 45, 4, 164, 255, 148, 156, 47, 91, 59, 0, 225, 221, 183, 158, 112, 103, 125, 65, 190, 202, 130, 168, 63, 109, 15, 13, 199, 231, 174, 128, 75, 117, 15, 104, 73, 203, 213, 157, 177, 108, 79, 19, 68, 231, 224, 144, 189, 105, 104, 43, 57, 191, 195, 248, 171, 82, 67, 1, 29, 200, 244, 174, 181, 50, 38, 89, 21, 55, 248, 145, 163, 139, 85, 65, 12, 18, 201, 241, 155, 136, 93, 106, 23, 6, 234, 196, 189, 216, 98, 80, 22, 8, 210, 209, 243, 180, 177, 45, 106, 8, 76, 162, 243, 234, 158, 80, 87, 98, 32, 246, 246, 182, 137, 92, 26, 54, 32, 233, 206, 152, 164, 82, 107, 1, 8, 209, 244, 136, 189, 156, 73, 15, 63, 16, 248, 147, 164, 192, 88, 68, 17, 23, 248, 224, 155, 173, 100, 20, 15, 95, 232, 219, 157, 176, 66, 67, 8, 22, 216, 143, 205, 140, 148, 70, 113, 24, 64, 238, 134, 164, 158, 71, 106, 48, 69, 241, 245, 162, 222, 118, 104, 127, 34, 248, 207, 177, 137, 97, 111, 33, 59, 246, 170, 232, 174, 196, 77, 84, 12, 45, 195, 251, 133, 176, 96, 71, 31, 31, 233, 151, 174, 131, 106, 107, 32, 16, 230, 228, 241, 217 }, 47));

    private static final Map<String, String> MAP = new HashMap<>();
    static {
        MAP.put(UrlObfuscator.decode(new int[] { 41, 49, 26, 248, 196, 245, 146, 109, 85, 59 }, 64), F0);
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
