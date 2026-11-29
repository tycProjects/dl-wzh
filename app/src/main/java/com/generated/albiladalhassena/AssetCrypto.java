package com.generated.albiladalhassena;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// Decrypts EmbeddedAssets' bundled site content (AES-256-CBC, one random
// IV per file prepended to that file's ciphertext). The key intentionally
// lives inside decrypt()'s method body -- see the comment in
// embedAssetsAsCode (server.js) for exactly why that placement matters
// once Dex2C hardening runs on this class.
final class AssetCrypto {
    static byte[] decrypt(byte[] ivAndCipherText) {
        try {
            byte[] key = { (byte)0x29, (byte)0xcc, (byte)0xb6, (byte)0x10, (byte)0x50, (byte)0xfa, (byte)0x26, (byte)0xa1, (byte)0xb4, (byte)0xc4, (byte)0x59, (byte)0xea, (byte)0x63, (byte)0xed, (byte)0xcc, (byte)0x82, (byte)0xf8, (byte)0xb3, (byte)0xab, (byte)0x32, (byte)0xb8, (byte)0x7c, (byte)0x00, (byte)0x50, (byte)0xa5, (byte)0x64, (byte)0x73, (byte)0x85, (byte)0xc1, (byte)0x75, (byte)0x42, (byte)0x1e };
            byte[] iv = new byte[16];
            System.arraycopy(ivAndCipherText, 0, iv, 0, 16);
            byte[] cipherText = new byte[ivAndCipherText.length - 16];
            System.arraycopy(ivAndCipherText, 16, cipherText, 0, cipherText.length);
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
            return cipher.doFinal(cipherText);
        } catch (Exception e) {
            throw new RuntimeException("Asset decrypt failed", e);
        }
    }

    private AssetCrypto() {}
}
