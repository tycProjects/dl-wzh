package com.skyzenhub.apkbuilder;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AxmlStringPatcher {

    public static byte[] patchManifest(byte[] axmlBytes, Map<String, String> exactReplacements) {
        if (axmlBytes == null || axmlBytes.length < 16) {
            throw new IllegalArgumentException("Invalid AXML file");
        }
        ByteBuffer buf = ByteBuffer.wrap(axmlBytes).order(ByteOrder.LITTLE_ENDIAN);
        int type = buf.getShort(0) & 0xFFFF;
        int headerSize = buf.getShort(2) & 0xFFFF;
        if (type != 0x0003) {
            throw new IllegalArgumentException("Not a valid binary AXML file (type=" + type + ")");
        }
        return patchChunkWithStringPool(axmlBytes, headerSize, exactReplacements);
    }

    static byte[] patchChunkWithStringPool(byte[] data, int poolOffset, Map<String, String> exactReplacements) {
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int poolType = buf.getShort(poolOffset) & 0xFFFF;
        int poolHeaderSize = buf.getShort(poolOffset + 2) & 0xFFFF;
        int oldPoolSize = buf.getInt(poolOffset + 4);
        if (poolType != 0x0001) {
            throw new IllegalArgumentException("Expected RES_STRING_POOL_TYPE at offset " + poolOffset);
        }

        int stringCount = buf.getInt(poolOffset + 8);
        int styleCount = buf.getInt(poolOffset + 12);
        int flags = buf.getInt(poolOffset + 16);
        int oldStringsStart = buf.getInt(poolOffset + 20);
        int oldStylesStart = buf.getInt(poolOffset + 24);
        boolean isUtf8 = (flags & 0x100) != 0;

        int offsetsTableStart = poolOffset + poolHeaderSize;
        List<String> strings = new ArrayList<>(stringCount);
        for (int i = 0; i < stringCount; i++) {
            int strRelOffset = buf.getInt(offsetsTableStart + i * 4);
            int strAbsOffset = poolOffset + oldStringsStart + strRelOffset;
            String s = isUtf8 ? readUtf8String(data, strAbsOffset) : readUtf16String(data, strAbsOffset);
            if (exactReplacements.containsKey(s)) {
                s = exactReplacements.get(s);
            }
            strings.add(s);
        }

        // Rebuild string data
        ByteArrayOutputStream strDataOut = new ByteArrayOutputStream();
        int[] newStringOffsets = new int[stringCount];
        for (int i = 0; i < stringCount; i++) {
            newStringOffsets[i] = strDataOut.size();
            byte[] encoded = isUtf8 ? encodeUtf8String(strings.get(i)) : encodeUtf16String(strings.get(i));
            strDataOut.write(encoded, 0, encoded.length);
        }
        // Pad string data to 4-byte boundary
        while ((strDataOut.size() % 4) != 0) {
            strDataOut.write(0);
        }
        byte[] newStringData = strDataOut.toByteArray();

        // Copy raw style offsets and style data if present
        int styleOffsetsSize = styleCount * 4;
        byte[] styleOffsetsBytes = new byte[styleOffsetsSize];
        byte[] styleDataBytes = new byte[0];
        if (styleCount > 0 && oldStylesStart > 0) {
            System.arraycopy(data, offsetsTableStart + stringCount * 4, styleOffsetsBytes, 0, styleOffsetsSize);
            int styleDataLen = oldPoolSize - oldStylesStart;
            if (styleDataLen > 0) {
                styleDataBytes = new byte[styleDataLen];
                System.arraycopy(data, poolOffset + oldStylesStart, styleDataBytes, 0, styleDataLen);
            }
        }

        int newStringsStart = poolHeaderSize + stringCount * 4 + styleOffsetsSize;
        int newStylesStart = (styleCount > 0) ? (newStringsStart + newStringData.length) : 0;
        int unpaddedPoolSize = newStringsStart + newStringData.length + styleDataBytes.length;
        int pad = (4 - (unpaddedPoolSize % 4)) % 4;
        int newPoolSize = unpaddedPoolSize + pad;

        ByteArrayOutputStream newPoolOut = new ByteArrayOutputStream(newPoolSize);
        ByteBuffer hdr = ByteBuffer.allocate(poolHeaderSize).order(ByteOrder.LITTLE_ENDIAN);
        // Copy original header bytes first (preserves any extra header bytes)
        hdr.put(data, poolOffset, poolHeaderSize);
        hdr.putShort(0, (short) 0x0001);
        hdr.putShort(2, (short) poolHeaderSize);
        hdr.putInt(4, newPoolSize);
        hdr.putInt(8, stringCount);
        hdr.putInt(12, styleCount);
        hdr.putInt(16, flags);
        hdr.putInt(20, newStringsStart);
        hdr.putInt(24, newStylesStart);
        newPoolOut.write(hdr.array(), 0, poolHeaderSize);

        ByteBuffer offBuf = ByteBuffer.allocate(stringCount * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int off : newStringOffsets) {
            offBuf.putInt(off);
        }
        newPoolOut.write(offBuf.array(), 0, stringCount * 4);
        if (styleOffsetsSize > 0) {
            newPoolOut.write(styleOffsetsBytes, 0, styleOffsetsSize);
        }
        newPoolOut.write(newStringData, 0, newStringData.length);
        if (styleDataBytes.length > 0) {
            newPoolOut.write(styleDataBytes, 0, styleDataBytes.length);
        }
        for (int i = 0; i < pad; i++) {
            newPoolOut.write(0);
        }
        byte[] newPoolBytes = newPoolOut.toByteArray();

        int delta = newPoolSize - oldPoolSize;
        int newTotalSize = data.length + delta;
        byte[] result = new byte[newTotalSize];

        // Copy pre-pool header
        System.arraycopy(data, 0, result, 0, poolOffset);
        // Copy new string pool
        System.arraycopy(newPoolBytes, 0, result, poolOffset, newPoolSize);
        // Copy remaining chunks after old pool
        int tailOffset = poolOffset + oldPoolSize;
        int tailLen = data.length - tailOffset;
        if (tailLen > 0) {
            System.arraycopy(data, tailOffset, result, poolOffset + newPoolSize, tailLen);
        }

        // Update top-level file size at offset 4
        ByteBuffer resBuf = ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN);
        resBuf.putInt(4, newTotalSize);
        return result;
    }

    private static String readUtf8String(byte[] data, int offset) {
        int pos = offset;
        // Skip UTF-16 length
        int u16len = data[pos++] & 0xFF;
        if ((u16len & 0x80) != 0) {
            pos++;
        }
        // Read UTF-8 byte length
        int u8len = data[pos++] & 0xFF;
        if ((u8len & 0x80) != 0) {
            u8len = ((u8len & 0x7F) << 8) | (data[pos++] & 0xFF);
        }
        return new String(data, pos, u8len, StandardCharsets.UTF_8);
    }

    private static byte[] encodeUtf8String(String s) {
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        int u16len = s.length();
        int u8len = utf8.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(utf8.length + 5);
        if (u16len < 0x80) {
            out.write(u16len);
        } else {
            out.write(((u16len >> 8) & 0x7F) | 0x80);
            out.write(u16len & 0xFF);
        }
        if (u8len < 0x80) {
            out.write(u8len);
        } else {
            out.write(((u8len >> 8) & 0x7F) | 0x80);
            out.write(u8len & 0xFF);
        }
        out.write(utf8, 0, utf8.length);
        out.write(0);
        return out.toByteArray();
    }

    private static String readUtf16String(byte[] data, int offset) {
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int pos = offset;
        int len = buf.getShort(pos) & 0xFFFF;
        pos += 2;
        if ((len & 0x8000) != 0) {
            int low = buf.getShort(pos) & 0xFFFF;
            pos += 2;
            len = ((len & 0x7FFF) << 16) | low;
        }
        return new String(data, pos, len * 2, StandardCharsets.UTF_16LE);
    }

    private static byte[] encodeUtf16String(String s) {
        byte[] utf16 = s.getBytes(StandardCharsets.UTF_16LE);
        int len = s.length();
        ByteArrayOutputStream out = new ByteArrayOutputStream(utf16.length + 6);
        if (len < 0x8000) {
            out.write(len & 0xFF);
            out.write((len >> 8) & 0xFF);
        } else {
            int high = ((len >> 16) & 0x7FFF) | 0x8000;
            int low = len & 0xFFFF;
            out.write(high & 0xFF);
            out.write((high >> 8) & 0xFF);
            out.write(low & 0xFF);
            out.write((low >> 8) & 0xFF);
        }
        out.write(utf16, 0, utf16.length);
        out.write(0);
        out.write(0);
        return out.toByteArray();
    }
}
