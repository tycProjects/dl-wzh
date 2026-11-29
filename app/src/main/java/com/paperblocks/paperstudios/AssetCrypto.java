package com.paperblocks.paperstudios;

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
            byte[] key = { (byte)0xc0, (byte)0x9e, (byte)0x43, (byte)0xe1, (byte)0x23, (byte)0x26, (byte)0xe6, (byte)0x7f, (byte)0x84, (byte)0x07, (byte)0x3a, (byte)0x1e, (byte)0xd6, (byte)0xae, (byte)0x6f, (byte)0x36, (byte)0x21, (byte)0x2e, (byte)0x36, (byte)0x3d, (byte)0x2c, (byte)0x24, (byte)0xa3, (byte)0x19, (byte)0x16, (byte)0x3d, (byte)0x7f, (byte)0xa4, (byte)0x2e, (byte)0xdf, (byte)0xdd, (byte)0x4e };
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
