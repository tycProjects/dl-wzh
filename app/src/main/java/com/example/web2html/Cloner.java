package com.example.web2html;

import android.util.Base64;
import android.util.Base64OutputStream;
import android.webkit.CookieManager;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

class Cloner {
    private static final int MAX = 8 * 1024 * 1024;
    private static final Pattern IMPORT = Pattern.compile("@import\\s+(?:url\\()?\\s*['\"]?([^'\")\\s;]+)['\"]?\\s*\\)?([^;]*);");
    private static final Pattern URLS = Pattern.compile("url\\(\\s*['\"]?([^'\")]+)['\"]?\\s*\\)");
    private final String agent;
    private final Map<String, String> cache = new HashMap<>();

    private final File dir;
    private final List<String> mimes = new ArrayList<>();
    private static final Pattern TOKEN = Pattern.compile("__W2H_(\\d+)__");

    // Tài nguyên được ghi ra file tạm, DOM chỉ giữ mã thay thế để không tràn RAM
    Cloner(String agent, File cacheDir) {
        this.agent = agent;
        dir = new File(cacheDir, "w2h");
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
    }

    File build(String html, String base) throws IOException {
        Document d = Jsoup.parse(html, base);
        // Bản lưu tĩnh: bỏ script và không cho form gửi dữ liệu đi
        d.select("script, noscript, iframe, object, embed, base, meta[http-equiv], link[rel=preload], link[rel=modulepreload]").remove();
        for (Element e : d.getAllElements()) {
            List<String> bad = new ArrayList<>();
            for (Attribute a : e.attributes())
                if (a.getKey().startsWith("on") || a.getValue().trim().toLowerCase().startsWith("javascript:"))
                    bad.add(a.getKey());
            for (String k : bad) e.removeAttr(k);
        }
        d.select("form").removeAttr("action");
        d.select("[formaction]").removeAttr("formaction");
        d.select("input[type=password]").removeAttr("name").removeAttr("value").attr("disabled", "");

        for (Element l : d.select("link[rel~=(?i)stylesheet]")) {
            String u = l.absUrl("href");
            byte[] data = fetch(u);
            if (data == null) continue;
            Element s = new Element("style");
            if (l.hasAttr("media")) s.attr("media", l.attr("media"));
            s.appendChild(new DataNode(css(new String(data, StandardCharsets.UTF_8), u, 0)));
            l.replaceWith(s);
        }
        for (Element s : d.select("style")) {
            String c = css(s.data(), base, 0);
            s.empty().appendChild(new DataNode(c));
        }
        for (Element e : d.select("[style]")) e.attr("style", css(e.attr("style"), base, 0));
        for (Element e : d.select("img[src], input[type=image][src], video[poster], link[rel~=(?i)icon]")) {
            String key = e.hasAttr("poster") ? "poster" : e.tagName().equals("link") ? "href" : "src";
            e.attr(key, dataUri(e.absUrl(key), e.attr(key)));
            e.removeAttr("srcset");
        }
        for (Element a : d.select("a[href]"))
            if (!a.attr("href").startsWith("#")) a.attr("href", a.absUrl("href"));
        d.head().prependElement("meta").attr("charset", "utf-8");
        d.head().appendChild(new Comment(" Bản lưu offline từ: " + base.replace("--", "%2D%2D") + " "));
        d.outputSettings().prettyPrint(false);
        String page = d.outerHtml();
        File out = new File(dir, "result.html");
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(out))) {
            o.write("<!DOCTYPE html>\n".getBytes(StandardCharsets.UTF_8));
            Matcher m = TOKEN.matcher(page);
            int last = 0;
            while (m.find()) {
                int id = Integer.parseInt(m.group(1));
                if (id >= mimes.size()) continue;
                o.write(page.substring(last, m.start()).getBytes(StandardCharsets.UTF_8));
                last = m.end();
                o.write(("data:" + mimes.get(id) + ";base64,").getBytes(StandardCharsets.UTF_8));
                try (InputStream in = new FileInputStream(new File(dir, "r" + id));
                     OutputStream b64 = new Base64OutputStream(o, Base64.NO_WRAP | Base64.NO_CLOSE)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) b64.write(buf, 0, n);
                }
            }
            o.write(page.substring(last).getBytes(StandardCharsets.UTF_8));
        }
        return out;
    }

    private String css(String text, String base, int depth) {
        Matcher m = IMPORT.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String u = resolve(base, m.group(1));
            byte[] data = depth < 3 ? fetch(u) : null;
            String inner = data == null ? "" : css(new String(data, StandardCharsets.UTF_8), u, depth + 1);
            String media = m.group(2).trim();
            if (!media.isEmpty()) inner = "@media " + media + "{" + inner + "}";
            m.appendReplacement(sb, Matcher.quoteReplacement(inner));
        }
        m.appendTail(sb);
        m = URLS.matcher(sb.toString());
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String raw = m.group(1).trim();
            String v = raw.startsWith("data:") || raw.startsWith("#")
                    ? m.group() : "url(\"" + dataUri(resolve(base, raw), raw) + "\")";
            m.appendReplacement(out, Matcher.quoteReplacement(v));
        }
        m.appendTail(out);
        return out.toString();
    }

    private String resolve(String base, String rel) {
        try { return new URL(new URL(base), rel).toString(); }
        catch (MalformedURLException e) { return rel; }
    }

    private String dataUri(String url, String fallback) {
        if (!url.startsWith("http")) return fallback;
        String hit = cache.get(url);
        if (hit != null) return hit;
        byte[] data = fetch(url);
        String out = url; // tải lỗi thì giữ link gốc
        if (data != null) {
            try (OutputStream f = new FileOutputStream(new File(dir, "r" + mimes.size()))) {
                f.write(data);
                out = "__W2H_" + mimes.size() + "__";
                mimes.add(mime(url));
            } catch (IOException ignored) { }
        }
        cache.put(url, out);
        return out;
    }

    private String mime(String url) {
        String p = url.split("[?#]")[0].toLowerCase();
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".ttf")) return "font/ttf";
        return "image/jpeg";
    }

    private byte[] fetch(String url) {
        if (!url.startsWith("http")) return null;
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", agent);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) c.setRequestProperty("Cookie", cookie);
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX) return null;
                }
                return out.toByteArray();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
