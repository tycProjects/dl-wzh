package com.generated.tools;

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
            byte[] key = { (byte)0x9d, (byte)0xd2, (byte)0xf1, (byte)0xcb, (byte)0xda, (byte)0x32, (byte)0x35, (byte)0xb6, (byte)0x96, (byte)0x6e, (byte)0x5d, (byte)0x60, (byte)0xf1, (byte)0xb4, (byte)0x82, (byte)0xa6, (byte)0x00, (byte)0x5a, (byte)0xad, (byte)0x85, (byte)0x65, (byte)0x84, (byte)0xcc, (byte)0xcb, (byte)0x2c, (byte)0xd7, (byte)0xde, (byte)0xe5, (byte)0xaf, (byte)0x36, (byte)0xbb, (byte)0x35 };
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
