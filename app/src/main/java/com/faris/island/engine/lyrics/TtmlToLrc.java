package com.faris.island.engine.lyrics;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import java.io.StringReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * TTML (format lirik Apple Music) menjadi LRC per baris. Timing per kata/suku kata diabaikan karena model
 * lirik Aether hanya menyimpan satu waktu per baris. Satu {@code <p begin="...">} menjadi satu baris.
 *
 * Terjemahan, romanisasi, dan suara latar (x-bg) dibuang: itu bukan baris yang dinyanyikan utama dan akan
 * menggandakan baris. Dokumen yang tidak bisa diurai menghasilkan string kosong.
 */
public final class TtmlToLrc {
    private static final Set<String> SKIPPED_ROLES = new HashSet<>(Arrays.asList("x-translation", "x-roman", "x-bg"));

    private TtmlToLrc() {}

    public static String convert(String ttml) {
        if (ttml == null || ttml.isEmpty()) return "";
        Element root = parse(ttml);
        if (root == null) return "";
        NodeList paragraphs = root.getElementsByTagName("p");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < paragraphs.getLength(); i++) {
            Element p = (Element) paragraphs.item(i);
            String begin = p.getAttribute("begin");
            if (begin.isEmpty()) continue;
            long ms = parseTimeMs(begin);
            if (ms < 0) continue;
            String text = collapse(textOf(p));
            if (text.isEmpty()) continue;
            out.append('[').append(format(ms)).append(']').append(text).append('\n');
        }
        return out.toString();
    }

    private static Element parse(String ttml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            // Lirik datang dari host pihak ketiga: entitas eksternal dimatikan; DTD dimatikan bila parser mendukungnya.
            setFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
            setFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
            setFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
            setFeature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(ttml))).getDocumentElement();
        } catch (Exception e) {
            return null;
        }
    }

    private static void setFeature(DocumentBuilderFactory f, String name, boolean value) {
        try {
            f.setFeature(name, value);
        } catch (Exception ignored) {
            // Fitur opsional: tidak didukung parser Android tertentu. Entitas eksternal tetap tidak diurai.
        }
    }

    /** Teks p tanpa baris terjemahan, romanisasi, atau suara latar. */
    private static String textOf(Node node) {
        StringBuilder sb = new StringBuilder();
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
                sb.append(child.getNodeValue());
            } else if (child.getNodeType() == Node.ELEMENT_NODE) {
                Element e = (Element) child;
                String role = e.getAttribute("ttm:role");
                if (SKIPPED_ROLES.contains(role)) continue;
                sb.append(textOf(e));
            }
        }
        return sb.toString();
    }

    private static String collapse(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    /** "27.395", "1:02.5", "00:01:02.500" -> milidetik. -1 bila tidak bisa diurai. */
    static long parseTimeMs(String raw) {
        String t = raw.trim();
        try {
            String[] parts = t.split(":");
            double seconds = 0;
            for (String part : parts) seconds = seconds * 60 + Double.parseDouble(part);
            if (seconds < 0 || Double.isNaN(seconds)) return -1;
            return Math.round(seconds * 1000d);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** [mm:ss.xx] dengan dua digit centisecond, sesuai format yang dibaca LrcParser. */
    static String format(long ms) {
        long cs = ms / 10;
        long minutes = cs / 6000;
        long seconds = (cs / 100) % 60;
        long centis = cs % 100;
        return String.format(Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centis);
    }
}
