package com.example.merge;

import android.content.ContentResolver;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** Read-only ELF file inspector. It never writes to the selected library. */
public final class LibReader {
    private static final int MAX_FILE = 160 * 1024 * 1024;
    private static final int MAX_SECTIONS = 4096;
    private static final int MAX_SYMBOLS = 90000;
    private static final int MAX_STRINGS = 1200;
    private LibReader() {}

    public static String inspect(ContentResolver resolver, Uri uri) {
        try {
            byte[] data = readAll(resolver.openInputStream(uri));
            if (data.length < 16 || data[0] != 0x7f || data[1] != 'E' || data[2] != 'L' || data[3] != 'F')
                return "FILE TYPE: Not an ELF library\nThe selected file does not contain a valid ELF identification header.\nFile size: " + data.length + " bytes";
            int cls = data[4] & 255, enc = data[5] & 255;
            if ((cls != 1 && cls != 2) || (enc != 1 && enc != 2)) return "ELF detected, but class or byte order is unsupported.";
            ByteOrder order = enc == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
            ByteBuffer b = ByteBuffer.wrap(data).order(order);
            boolean is64 = cls == 2;
            int type = u16(b, 16), machine = u16(b, 18);
            long entry = is64 ? b.getLong(24) : u32(b, 24);
            long phoff = is64 ? b.getLong(32) : u32(b, 28);
            long shoff = is64 ? b.getLong(40) : u32(b, 32);
            int ehsize = u16(b, is64 ? 52 : 40);
            int phentsize = u16(b, is64 ? 54 : 42), phnum = u16(b, is64 ? 56 : 44);
            int shentsize = u16(b, is64 ? 58 : 46), shnum = u16(b, is64 ? 60 : 48), shstrndx = u16(b, is64 ? 62 : 50);
            StringBuilder out = new StringBuilder();
            out.append("ELF LIBRARY CONTENT REPORT\n==========================\n");
            out.append("File size: ").append(data.length).append(" bytes ( ").append(data.length / 1024).append(" KB )\n");
            out.append("ELF class: ").append(is64 ? "64-bit" : "32-bit").append("\nByte order: ").append(enc == 1 ? "Little-endian" : "Big-endian").append("\n");
            out.append("Architecture: ").append(machineName(machine)).append(" (machine ").append(machine).append(")\n");
            out.append("File type: ").append(typeName(type)).append("\nEntry point: 0x").append(Long.toHexString(entry)).append("\n");
            out.append("ELF header size: ").append(ehsize).append(" bytes\nProgram headers: ").append(phnum).append("\nSection headers: ").append(shnum).append("\n");

            List<Sec> sections = parseSections(b, data.length, is64, shoff, shentsize, shnum, shstrndx);
            out.append("\nSECTIONS (name | type | size | offset)\n-------------------------------------\n");
            if (sections.isEmpty()) out.append("No section table available.\n");
            for (Sec s : sections) out.append(s.name).append(" | ").append(sectionType(s.type)).append(" | ").append(s.size).append(" | 0x").append(Long.toHexString(s.offset)).append("\n");

            out.append("\nDYNAMIC SYMBOLS (actual entries from ELF symbol tables)\n-------------------------------------------------------\n");
            int symCount = 0;
            for (Sec s : sections) {
                if (s.type != 2 && s.type != 11) continue;
                if (s.link < 0 || s.link >= sections.size()) continue;
                Sec str = sections.get(s.link);
                long ent = s.entsize > 0 ? s.entsize : (is64 ? 24 : 16);
                if (ent <= 0) continue;
                long count = Math.min(s.size / ent, MAX_SYMBOLS - symCount);
                for (int i = 0; i < count; i++) {
                    long pos = s.offset + i * ent;
                    if (!range(data, pos, ent)) break;
                    long nameOff = u32(b, (int)pos);
                    int info = data[(int)(pos + (is64 ? 4 : 12))] & 255;
                    int bind = (info >>> 4) & 15;
                    int symType = info & 15;
                    long value = is64 ? b.getLong((int)pos + 8) : u32(b, (int)pos + 4);
                    long size = is64 ? b.getLong((int)pos + 16) : u32(b, (int)pos + 8);
                    String name = cString(data, str.offset + nameOff, Math.max(0, str.size - nameOff));
                    if (!name.isEmpty()) {
                        out.append(String.format(java.util.Locale.US,
                            "[%d] %s | %s | %s | value=0x%x | size=%d\n",
                            i, symbolType(symType), symbolBind(bind), name, value, size));
                        symCount++;
                    }
                }
                if (symCount >= MAX_SYMBOLS) break;
            }
            if (symCount == 0) out.append("No symbol names found (symbols may be stripped).\n");
            else out.append("Symbols listed: ").append(symCount).append("\n");

            out.append("\nFEATURE DETECTION (STATIC EVIDENCE ONLY)\n----------------------------------------\n");
            appendFeatureDetection(out, data);

            out.append("\nREADABLE STRINGS (sample)\n-------------------------\n");
            int strings = appendStrings(out, data);
            if (strings == 0) out.append("No readable strings found.\n");
            out.append("\nINSPECTION NOTES\n----------------\nReadable metadata and feature evidence only. The original file was not changed.\nAll symbol entries available in the ELF symbol tables are listed up to the parser safety limit. Stripped libraries may not contain a full .symtab.");
            return out.toString();
        } catch (Exception e) {
            return "Could not read library: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        if (in == null) throw new Exception("Unable to open selected document.");
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192]; int n;
            while ((n = input.read(buf)) != -1) {
                if (out.size() + n > MAX_FILE) throw new Exception("File exceeds the 160 MB inspection limit.");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }
    private static int u16(ByteBuffer b, int p) { return b.getShort(p) & 0xffff; }
    private static long u32(ByteBuffer b, int p) { return b.getInt(p) & 0xffffffffL; }
    private static boolean range(byte[] d, long p, long n) { return p >= 0 && n >= 0 && p <= d.length && n <= d.length - p; }
    private static String cString(byte[] d, long off, long max) {
        if (!range(d, off, 1)) return "";
        int p = (int)off, end = (int)Math.min(d.length, off + Math.max(0, max)); int q = p;
        while (q < end && d[q] != 0) q++;
        return new String(d, p, q-p, Charset.forName("UTF-8"));
    }
    private static class Sec { String name=""; long type, offset, size, entsize; int link; }
    private static List<Sec> parseSections(ByteBuffer b, int fileLen, boolean is64, long off, int ent, int count, int namesIndex) {
        List<Sec> list = new ArrayList<>();
        if (off <= 0 || ent < (is64 ? 64 : 40) || count <= 0 || count > MAX_SECTIONS || off + (long)ent*count > fileLen) return list;
        for (int i=0;i<count;i++) {
            int p=(int)(off+(long)i*ent); Sec s=new Sec(); long name=u32(b,p); s.type=u32(b,p+4);
            if (is64) { s.offset=b.getLong(p+24); s.size=b.getLong(p+32); s.link=b.getInt(p+40); s.entsize=b.getLong(p+56); }
            else { s.offset=u32(b,p+16); s.size=u32(b,p+20); s.link=(int)u32(b,p+24); s.entsize=u32(b,p+36); }
            if (!range(b.array(),s.offset,s.size)) { s.offset=0; s.size=0; }
            s.name=""+(name); list.add(s);
        }
        if (namesIndex>=0 && namesIndex<list.size()) { Sec ns=list.get(namesIndex); for(Sec s:list) { try { s.name=cString(b.array(),ns.offset+Long.parseLong(s.name),ns.size-Long.parseLong(s.name)); } catch(Exception e){s.name="<unnamed>";} } }
        return list;
    }
    private static void appendFeatureDetection(StringBuilder out, byte[] data) {
        String[][] checks = new String[][] {
            {"HOME2K Custom Home / Menu System", "HOME2K v26", "HOME2K PARTS", "new home screen"},
            {"ROSTER27 Manage Roster System", "ROSTER27 v5.9", "ROSTER27 Sebastian2K", "ROSTER27"},
            {"Blacktop Screen Replacement", "blacktop=1", "BlacktopMenu_CourtSelect", "blacktop screens stable"},
            {"Edit Player / Shoes & Accessories", "Shoes & Accessories page added", "[edit] unlock:", "[sebfix3] Shoe row added"},
            {"Practice / Freestyle", "practice", "freestyle", "scrimmage"},
            {"Training / Drills", "trainingcamp", "training_camp", "practice_drill", "drill"},
            {"Jersey / Uniform", "jersey", "uniform"},
            {"Shoes / Footwear", "shoe", "footwear", "sneaker"},
            {"Replay / Camera", "replay", "camera", "instant_replay"},
            {"Tutorial / 2KU", "2ku", "tutorial", "teach_moves"},
            {"Shot / Shooting", "shot", "shooting", "layup", "jumpshot"},
            {"Menu / UI", "menu", "hud", "scoreboard", "navigation"}
        };
        for (String[] check : checks) {
            String found = null;
            for (int i = 1; i < check.length; i++) {
                if (containsAsciiIgnoreCase(data, check[i])) { found = check[i]; break; }
            }
            out.append(check[0]).append(" | ").append(found == null ? "NOT FOUND" : "DETECTED")
               .append(" | evidence: ").append(found == null ? "No matching readable text found" : "contains '" + found + "'").append("\n");
        }
        out.append("NOTE: DETECTED means matching readable feature markers exist in the file. It does not prove the feature is active or unlocked in-game. Mod-family names above are based on embedded readable labels/config text.\n");
    }
    private static boolean containsAsciiIgnoreCase(byte[] data, String needle) {
        int n = needle.length();
        if (n == 0 || n > data.length) return false;
        for (int i = 0; i <= data.length - n; i++) {
            if (lowerAscii(data[i]) != needle.charAt(0)) continue;
            int j = 1;
            while (j < n && lowerAscii(data[i + j]) == needle.charAt(j)) j++;
            if (j == n) return true;
        }
        return false;
    }
    private static char lowerAscii(byte b) {
        int c = b & 255;
        return (char)(c >= 'A' && c <= 'Z' ? c + 32 : c);
    }
    private static int appendStrings(StringBuilder out, byte[] d) {
        int count=0, start=-1;
        for(int i=0;i<=d.length && count<MAX_STRINGS;i++) {
            boolean printable=i<d.length && (d[i]>=32 && d[i]<=126 || (d[i]&255)>=0xC2);
            if(printable && start<0) start=i;
            if((!printable || i==d.length) && start>=0) { int len=i-start; if(len>=5) { String s=new String(d,start,len,Charset.forName("UTF-8")).replace('\n',' '); if(s.length()>180)s=s.substring(0,180)+"…"; out.append(s).append("\n"); count++; } start=-1; }
        }
        return count;
    }
    private static void appendHex(StringBuilder out, byte[] data, int start, int length) {
        for (int row = 0; row < length; row += 16) {
            out.append(String.format(java.util.Locale.US, "%08x  ", start + row));
            int end = Math.min(length, row + 16);
            for (int i = row; i < row + 16; i++) {
                if (i < end) out.append(String.format(java.util.Locale.US, "%02x ", data[start + i] & 255));
                else out.append("   ");
            }
            out.append(" ");
            for (int i = row; i < end; i++) {
                int c = data[start + i] & 255;
                out.append(c >= 32 && c <= 126 ? (char)c : '.');
            }
            out.append("\n");
        }
    }
    private static String symbolType(int t) { switch(t) { case 0:return "NOTYPE"; case 1:return "OBJECT"; case 2:return "FUNC"; case 3:return "SECTION"; case 4:return "FILE"; case 6:return "TLS"; case 10:return "IFUNC"; default:return "TYPE_"+t; } }
    private static String symbolBind(int b) { switch(b) { case 0:return "LOCAL"; case 1:return "GLOBAL"; case 2:return "WEAK"; case 10:return "GNU_UNIQUE"; default:return "BIND_"+b; } }
    private static String machineName(int m) { switch(m){case 3:return "x86";case 40:return "ARM";case 62:return "x86-64";case 183:return "AArch64";case 243:return "RISC-V";default:return "Unknown";} }
    private static String typeName(int t) { switch(t){case 1:return "Relocatable";case 2:return "Executable";case 3:return "Shared object (.so)";case 4:return "Core";default:return "Unknown ("+t+")";} }
    private static String sectionType(long t) { switch((int)t){case 0:return "NULL";case 1:return "PROGBITS";case 2:return "SYMTAB";case 3:return "STRTAB";case 4:return "RELA";case 6:return "DYNAMIC";case 7:return "NOTE";case 8:return "NOBITS";case 9:return "REL";case 11:return "DYNSYM";default:return "TYPE_"+t;} }
}
