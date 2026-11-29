package com.generated.lui;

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
            byte[] key = { (byte)0xcf, (byte)0xcb, (byte)0xe2, (byte)0x79, (byte)0xd6, (byte)0x6a, (byte)0xa5, (byte)0x73, (byte)0x29, (byte)0x53, (byte)0x39, (byte)0xca, (byte)0xff, (byte)0x6d, (byte)0x8d, (byte)0x5c, (byte)0x08, (byte)0x2f, (byte)0x7b, (byte)0xd1, (byte)0xbd, (byte)0x88, (byte)0x66, (byte)0x4d, (byte)0x14, (byte)0xe9, (byte)0x91, (byte)0x32, (byte)0xbb, (byte)0x91, (byte)0x73, (byte)0xd5 };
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
