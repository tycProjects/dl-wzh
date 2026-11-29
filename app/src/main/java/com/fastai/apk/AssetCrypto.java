package com.fastai.apk;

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
            byte[] key = { (byte)0xa9, (byte)0xed, (byte)0xd5, (byte)0x9c, (byte)0x52, (byte)0xd6, (byte)0xca, (byte)0x35, (byte)0x34, (byte)0x56, (byte)0x0d, (byte)0x65, (byte)0x14, (byte)0xbc, (byte)0x47, (byte)0xfa, (byte)0xb0, (byte)0x91, (byte)0x18, (byte)0xb1, (byte)0x90, (byte)0x5a, (byte)0xde, (byte)0xb4, (byte)0x0e, (byte)0x93, (byte)0xb2, (byte)0x25, (byte)0x84, (byte)0xf2, (byte)0xf8, (byte)0xfc };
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
