package com.skyzenhub.apkbuilder;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

public class ArscStringPatcher {

    public static byte[] patchArsc(byte[] arscBytes, Map<String, String> exactReplacements) {
        if (arscBytes == null || arscBytes.length < 16) {
            throw new IllegalArgumentException("Invalid ARSC file");
        }
        ByteBuffer buf = ByteBuffer.wrap(arscBytes).order(ByteOrder.LITTLE_ENDIAN);
        int type = buf.getShort(0) & 0xFFFF;
        int headerSize = buf.getShort(2) & 0xFFFF;
        if (type != 0x0002) {
            throw new IllegalArgumentException("Not a valid resources.arsc file (type=" + type + ")");
        }
        return AxmlStringPatcher.patchChunkWithStringPool(arscBytes, headerSize, exactReplacements);
    }
}
