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
            UrlObfuscator.decode(new int[] { 74, 12, 53, 255, 156, 129, 175, 114, 18, 5, 80, 241, 240, 131, 208, 82, 85, 85, 25, 15, 242, 149, 225, 151, 126, 14, 13, 19, 215, 203, 139, 134, 101, 31, 55, 14, 231, 250, 185, 190, 48, 81, 125, 41, 242, 224, 242, 213, 208, 39, 73, 36, 61, 247, 210, 156, 179, 98, 112, 30, 59, 240, 244, 190, 141, 122, 25, 1, 42, 253, 152, 177, 175, 124, 103, 1, 47, 243, 226, 146, 147, 172, 121, 78, 41, 43, 211, 219, 248, 156, 116, 118, 54, 49, 161, 214, 131, 161, 102, 84, 57, 2, 237, 218, 129, 131, 71, 67, 53, 52, 229, 248, 144, 236, 143, 77, 119, 41, 35, 208, 238, 180, 160, 119, 98, 42, 5, 191, 158, 166, 190, 56, 111, 39, 93, 208, 208, 171, 161, 61, 70, 53, 86, 214, 204, 210, 235, 141, 77, 99, 12, 52, 252, 238, 230, 152, 126, 88, 11, 20, 253, 200, 163, 137, 95, 123, 43, 48, 254, 204, 247, 215, 101, 122, 24, 80, 49, 247, 210, 171, 147, 109, 67, 108, 24, 236, 247, 164, 166, 120, 104, 21, 34, 185, 159, 165, 134, 64, 107, 113, 54, 194, 199, 168, 209, 108, 101, 48, 39, 71, 233, 243, 240, 170, 50, 113, 111, 69, 210, 193, 181, 158, 88, 8, 41, 61, 212, 245, 190, 210, 96, 69, 8, 19, 211, 230, 245, 214, 107, 74, 88, 108, 28, 179, 138, 177, 186, 104, 113, 35, 61, 211, 203, 235, 161, 67, 71, 33, 32, 194, 230, 153, 191, 79, 106, 44, 85, 211, 217, 146, 178, 116, 71, 17, 21, 16, 250, 219, 128, 147, 46, 98, 98, 30, 250, 232, 147, 187, 97, 107, 58, 40, 192, 224, 140, 165, 97, 19, 16, 23, 176, 202, 166, 134, 150, 119, 115, 5, 1, 208, 248, 148, 176, 127, 126, 108, 70, 200, 240, 138, 152, 123, 123, 54, 42, 249, 208, 139, 158, 87, 20, 21, 6, 173, 192, 170, 172, 204, 116, 117, 26, 13, 219, 254, 174, 181, 69, 123, 107, 26, 211, 159, 151, 197, 73, 64, 124, 45, 176, 152, 181, 130, 114, 77, 43, 48, 251, 216, 205, 152, 165, 113, 77, 28, 64, 250, 245, 180, 197, 95, 98, 61, 30, 253, 235, 190, 135, 110, 90, 63, 91, 225, 144, 167, 167, 84, 78, 19, 5, 232, 238, 221, 174, 181, 107, 125, 23, 74, 208, 245, 237, 187, 43, 6, 0, 58, 234, 232, 172, 223, 108, 66, 51, 58, 197, 243, 241, 217 }, 47));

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
