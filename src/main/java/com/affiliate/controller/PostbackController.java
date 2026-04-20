package com.affiliate.controller;

import com.affiliate.config.RabbitMQConfig;
import com.affiliate.dto.ApiResponse;
import com.affiliate.dto.ConversionEventDto;
import com.affiliate.model.Campaign;
import com.affiliate.service.PostbackSecurityService;
import com.affiliate.service.PostbackSecurityService.ValidationResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Secure Postback Controller — Chuẩn Production.
 *
 * URL Format (Merchant phải tuân thủ):
 * GET /api/v1/postback?slug=M2k8z
 *     &order_id=ORD-123
 *     &amount=99.99
 *     &commission=9.99          (tuỳ chọn)
 *     &timestamp=1712678901     (Unix epoch seconds)
 *     &nonce=a1b2c3d4e5f6       (chuỗi random unique mỗi request)
 *     &signature=abc123def456   (HMAC-SHA256 của "slug|order_id|amount|timestamp|nonce")
 *
 * Signature Formula:
 *   payload  = "{slug}|{order_id}|{amount}|{timestamp}|{nonce}"
 *   signature = HMAC-SHA256(secret_key, payload) → hex string
 */
@RestController
@RequestMapping("/api/v1/postback")
@RequiredArgsConstructor
@Slf4j
public class PostbackController {

    private final RabbitTemplate rabbitTemplate;
    private final PostbackSecurityService securityService;

    @GetMapping
    public ResponseEntity<?> receivePostback(
            @RequestParam("slug") String slug,
            @RequestParam("order_id") String orderId,
            @RequestParam("amount") String amountStr,
            @RequestParam(value = "commission", required = false) BigDecimal commission,
            @RequestParam("timestamp") String timestamp,
            @RequestParam("nonce") String nonce,
            @RequestParam("signature") String signature,
            HttpServletRequest request) {

        String clientIp = getClientIp(request);

        // ========== BỘ LỌC BẢO MẬT 4 LỚP ==========
        ValidationResult result = securityService.validatePostback(
                slug, orderId, amountStr, timestamp, nonce, signature, clientIp);

        if (!result.valid()) {
            log.warn("[POSTBACK REJECTED] ip={}, slug={}, reason={}", clientIp, slug, result.errorMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(result.errorMessage()));
        }

        // ========== VALIDATE AMOUNT ==========
        BigDecimal amount;
        try {
            amount = new BigDecimal(amountStr);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Giá trị đơn hàng phải > 0"));
            }
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Amount không hợp lệ"));
        }

        // ========== ĐẨY VÀO QUEUE ==========
        ConversionEventDto dto = ConversionEventDto.builder()
                .trackingSlug(slug)
                .orderId(orderId)
                .orderAmount(amount)
                .commissionAmount(commission)
                .customerIp(clientIp)
                .timestamp(LocalDateTime.now())
                .build();

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.CONVERSION_EXCHANGE,
                RabbitMQConfig.CONVERSION_ROUTING_KEY,
                dto
        );

        log.info("[POSTBACK ACCEPTED] slug={}, order_id={}, amount={}, ip={}", slug, orderId, amount, clientIp);
        return ResponseEntity.ok(ApiResponse.ok("Conversion đã được ghi nhận an toàn", null));
    }

    private String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0].trim();
    }
}
