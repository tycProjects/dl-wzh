package com.generated.rokoriweb;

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
            byte[] key = { (byte)0x02, (byte)0xae, (byte)0xc0, (byte)0xa3, (byte)0xff, (byte)0x7a, (byte)0x4e, (byte)0xef, (byte)0xb5, (byte)0xc8, (byte)0x21, (byte)0xe4, (byte)0x32, (byte)0x16, (byte)0xe7, (byte)0x90, (byte)0x0e, (byte)0x24, (byte)0x46, (byte)0x5b, (byte)0x67, (byte)0x6e, (byte)0x48, (byte)0x71, (byte)0xe7, (byte)0xc3, (byte)0x33, (byte)0xc7, (byte)0xc2, (byte)0x4e, (byte)0x6b, (byte)0xf8 };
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
