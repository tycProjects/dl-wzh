package com.algani.nobar;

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
            byte[] key = { (byte)0x06, (byte)0x69, (byte)0xf0, (byte)0xb9, (byte)0xd1, (byte)0xe4, (byte)0x34, (byte)0x28, (byte)0x81, (byte)0x59, (byte)0x29, (byte)0x75, (byte)0x46, (byte)0x36, (byte)0x39, (byte)0xef, (byte)0x3c, (byte)0x62, (byte)0x2f, (byte)0x97, (byte)0xc8, (byte)0xb8, (byte)0xdb, (byte)0x01, (byte)0x8e, (byte)0xeb, (byte)0xd5, (byte)0x16, (byte)0x7a, (byte)0x33, (byte)0x06, (byte)0x3e };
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
