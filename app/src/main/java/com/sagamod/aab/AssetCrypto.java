package com.sagamod.aab;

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
            byte[] key = { (byte)0x2e, (byte)0xd4, (byte)0x96, (byte)0x81, (byte)0x88, (byte)0x0d, (byte)0x2c, (byte)0x83, (byte)0x29, (byte)0x5e, (byte)0xe6, (byte)0x33, (byte)0x18, (byte)0xf5, (byte)0x78, (byte)0x74, (byte)0x03, (byte)0x61, (byte)0xac, (byte)0x32, (byte)0xae, (byte)0xa1, (byte)0x9f, (byte)0xde, (byte)0x1f, (byte)0xf7, (byte)0xc0, (byte)0xf2, (byte)0xd6, (byte)0xff, (byte)0x4f, (byte)0x72 };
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
