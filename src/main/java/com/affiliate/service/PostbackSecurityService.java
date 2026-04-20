package com.affiliate.service;

import com.affiliate.model.Campaign;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.ConversionEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/**
 * PostbackSecurityService — Bộ lọc bảo mật cấp Production cho Conversion Postback.
 *
 * 4 lớp phòng thủ chồng lên nhau:
 * 
 *   Layer 1: HMAC-SHA256 Signature  → Chống Fake Revenue (giả mạo đơn hàng)
 *   Layer 2: Timestamp Window (±5m) → Chống Replay Attack (phát lại request cũ)
 *   Layer 3: Nonce (Redis TTL 10m)  → Chống Replay Attack (mỗi nonce chỉ dùng 1 lần)
 *   Layer 4: Rate Limiter (Redis)   → Chống Spam (tối đa 60 postback/phút/IP)
 * 
 * Chuẩn tham khảo: AccessTrade, CJ Affiliate, Impact Radius.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PostbackSecurityService {

    private final CampaignRepository campaignRepository;
    private final ConversionEventRepository conversionEventRepository;
    private final StringRedisTemplate redisTemplate;

    private static final String HMAC_ALGO = "HmacSHA256";
    private static final long TIMESTAMP_WINDOW_SECONDS = 300; // ±5 phút
    private static final int RATE_LIMIT_PER_MINUTE = 60;

    // ========================================================================
    // PUBLIC: Validate toàn bộ request
    // ========================================================================

    public record ValidationResult(boolean valid, String errorMessage, Campaign campaign) {
        public static ValidationResult ok(Campaign c) { return new ValidationResult(true, null, c); }
        public static ValidationResult fail(String msg) { return new ValidationResult(false, msg, null); }
    }

    /**
     * Cổng kiểm tra chính. Chạy tuần tự 4 lớp bảo mật.
     */
    public ValidationResult validatePostback(
            String slug, String orderId, String amount,
            String timestamp, String nonce, String signature,
            String clientIp) {

        // --- Layer 0: Tìm Campaign ---
        Optional<Campaign> campaignOpt = campaignRepository.findByTrackingSlug(slug);
        if (campaignOpt.isEmpty()) {
            return ValidationResult.fail("Campaign không tồn tại");
        }
        Campaign campaign = campaignOpt.get();

        // --- Layer 1: HMAC Signature ---
        String secretKey = campaign.getPostbackSecretKey();
        if (secretKey == null || secretKey.isEmpty()) {
            return ValidationResult.fail("Campaign chưa được cấu hình Secret Key");
        }

        String rawPayload = slug + "|" + orderId + "|" + amount + "|" + timestamp + "|" + nonce;
        String expectedSignature = computeHmac(secretKey, rawPayload);
        if (expectedSignature == null || !expectedSignature.equalsIgnoreCase(signature)) {
            log.warn("[SECURITY] HMAC mismatch cho slug={}, ip={}", slug, clientIp);
            return ValidationResult.fail("Signature không hợp lệ");
        }

        // --- Layer 2: Timestamp Window ---
        try {
            long requestEpoch = Long.parseLong(timestamp);
            long now = Instant.now().getEpochSecond();
            long diff = Math.abs(now - requestEpoch);
            if (diff > TIMESTAMP_WINDOW_SECONDS) {
                log.warn("[SECURITY] Timestamp expired: diff={}s, slug={}, ip={}", diff, slug, clientIp);
                return ValidationResult.fail("Request đã hết hạn (timestamp quá cũ hoặc quá mới)");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.fail("Timestamp không hợp lệ (phải là Unix epoch seconds)");
        }

        // --- Layer 3: Nonce (Anti-Replay) ---
        String nonceKey = "postback:nonce:" + nonce;
        Boolean isNewNonce = redisTemplate.opsForValue().setIfAbsent(nonceKey, "1", Duration.ofMinutes(10));
        if (isNewNonce == null || !isNewNonce) {
            log.warn("[SECURITY] Replay attack detected: nonce={}, ip={}", nonce, clientIp);
            return ValidationResult.fail("Nonce đã được sử dụng (replay attack)");
        }

        // --- Layer 4: Rate Limiter ---
        String rateLimitKey = "postback:rate:" + clientIp;
        Long currentCount = redisTemplate.opsForValue().increment(rateLimitKey);
        if (currentCount != null && currentCount == 1) {
            redisTemplate.expire(rateLimitKey, Duration.ofMinutes(1));
        }
        if (currentCount != null && currentCount > RATE_LIMIT_PER_MINUTE) {
            log.warn("[SECURITY] Rate limit exceeded: ip={}, count={}", clientIp, currentCount);
            return ValidationResult.fail("Vượt quá giới hạn " + RATE_LIMIT_PER_MINUTE + " request/phút");
        }

        // --- Layer 5: Order Dedup ---
        if (conversionEventRepository.existsByOrderId(orderId)) {
            return ValidationResult.fail("Order ID đã tồn tại");
        }

        return ValidationResult.ok(campaign);
    }

    // ========================================================================
    // HMAC-SHA256
    // ========================================================================

    /**
     * Tính HMAC-SHA256 của payload với secret key.
     * Merchant phía bên kia cũng phải dùng đúng thuật toán này để sinh signature.
     */
    public String computeHmac(String secretKey, String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            SecretKeySpec keySpec = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), HMAC_ALGO);
            mac.init(keySpec);
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error("HMAC computation failed: {}", e.getMessage());
            return null;
        }
    }
}
