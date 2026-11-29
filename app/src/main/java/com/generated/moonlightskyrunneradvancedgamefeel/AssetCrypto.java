package com.generated.moonlightskyrunneradvancedgamefeel;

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
            byte[] key = { (byte)0xcc, (byte)0xe3, (byte)0x44, (byte)0xd4, (byte)0x69, (byte)0xcb, (byte)0x37, (byte)0xe4, (byte)0xf3, (byte)0xdf, (byte)0xaf, (byte)0x01, (byte)0xe2, (byte)0x3a, (byte)0xf3, (byte)0xe7, (byte)0xe4, (byte)0xfa, (byte)0x1b, (byte)0xc2, (byte)0x3f, (byte)0x78, (byte)0x6d, (byte)0x21, (byte)0xa6, (byte)0xed, (byte)0x72, (byte)0x98, (byte)0xe4, (byte)0x14, (byte)0x9f, (byte)0x7c };
            byte[] iv = new byte[16];
            System.arraycopy(ivAndCipherText, 0, iv, 0, 16);
            byte[] cipherText = new byte[ivAndCipherText.length - 16];
            System.arraycopy(ivAndCipherText, 16, cipherText, 0, cipherText.length);
            Cipher cipher = Cipher.getInstance(UrlObfuscator.decode(new int[] { 110, 11, 62, 163, 232, 136, 170, 39, 119, 13, 38, 215, 150, 146, 128, 100, 123, 87, 51, 27 }, 47));
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, UrlObfuscator.decode(new int[] { 1, 26, 45 }, 64)), new IvParameterSpec(iv));
            return cipher.doFinal(cipherText);
        } catch (Exception e) {
            throw new RuntimeException(UrlObfuscator.decode(new int[] { 16, 3, 252, 203, 185, 204, 111, 79, 42, 26, 254, 214, 177, 196, 101, 67, 40, 12, 26, 250 }, 81), e);
        }
    }

    private AssetCrypto() {}
}
