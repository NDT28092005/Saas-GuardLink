package com.affiliate.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Tiện ích mã hóa AES-256 cơ bản để bảo vệ các dữ liệu nhạy cảm như Cookies.
 * Key được lấy từ application.properties (shopee.encryption.key).
 */
@Component
public class EncryptionUtil {

    private static final String ALGORITHM = "AES";
    
    @Value("${shopee.encryption.key:default_secret_key_32_chars_12345}")
    private String secretKey;

    public String encrypt(String data) {
        try {
            SecretKeySpec keySpec = new SecretKeySpec(getFixedKey(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            byte[] encrypted = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("Lỗi mã hóa dữ liệu: " + e.getMessage());
        }
    }

    public String decrypt(String encryptedData) {
        try {
            SecretKeySpec keySpec = new SecretKeySpec(getFixedKey(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, keySpec);
            byte[] decoded = Base64.getDecoder().decode(encryptedData);
            byte[] decrypted = cipher.doFinal(decoded);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Lỗi giải mã dữ liệu: " + e.getMessage());
        }
    }

    /**
     * Đảm bảo key luôn đủ 32 bytes cho AES-256.
     */
    private byte[] getFixedKey() {
        byte[] keyBytes = new byte[32];
        byte[] providerBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        System.arraycopy(providerBytes, 0, keyBytes, 0, Math.min(providerBytes.length, 32));
        return keyBytes;
    }
}
