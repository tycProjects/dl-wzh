package com.generated.bubblicreationstudio;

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
            byte[] key = { (byte)0x34, (byte)0x42, (byte)0x73, (byte)0x2b, (byte)0x19, (byte)0xad, (byte)0xb5, (byte)0x80, (byte)0x33, (byte)0xb2, (byte)0xda, (byte)0x8b, (byte)0x4c, (byte)0x57, (byte)0xf2, (byte)0x0f, (byte)0x39, (byte)0xf6, (byte)0xb1, (byte)0x2a, (byte)0x46, (byte)0x0d, (byte)0x4b, (byte)0x69, (byte)0xc9, (byte)0x64, (byte)0x6d, (byte)0x6f, (byte)0xb1, (byte)0x10, (byte)0x77, (byte)0x4c };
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
