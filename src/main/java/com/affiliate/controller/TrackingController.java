package com.affiliate.controller;

import com.affiliate.dto.ClickEventDto;
import com.affiliate.model.Campaign;
import com.affiliate.repository.CampaignRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@RestController
@RequestMapping("/t")
@RequiredArgsConstructor
@Slf4j
public class TrackingController {

    private final CampaignRepository campaignRepository;
    private final StringRedisTemplate redisTemplate;
    private final RabbitTemplate rabbitTemplate;

    @GetMapping("/{slug}")
    public ResponseEntity<Void> handleShortLinkClick(
            @PathVariable String slug,
            HttpServletRequest request,
            @RequestHeader(value = "User-Agent", defaultValue = "") String userAgent,
            @RequestHeader(value = "Referer", defaultValue = "") String referer) {

        // Trong thực tế, hàm này nên kết hợp Redis Cache cho URL để không phải chọc DB
        Optional<Campaign> campaignOpt = campaignRepository.findByTrackingSlug(slug);
        
        if (campaignOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Campaign campaign = campaignOpt.get();

        // Thu thập thông tin client
        String ipAddress = getClientIp(request);
        
        // --- BƯỚC 1: FRAUD DETECTION BẰNG REDIS (O(1)) ---
        String fraudKey = "fraud:" + slug + ":" + ipAddress;
        Boolean isUnique = redisTemplate.opsForValue().setIfAbsent(fraudKey, "1", Duration.ofHours(24));
        boolean unique = isUnique != null ? isUnique : false;

        // --- BƯỚC 2: BUILD EVENT DTO VÀ ĐẨY VÀO RABBITMQ ---
        ClickEventDto clickEvent = ClickEventDto.builder()
                .trackingSlug(slug)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .refererUrl(referer)
                .isUnique(unique)
                .timestamp(LocalDateTime.now())
                .build();

        rabbitTemplate.convertAndSend(com.affiliate.config.RabbitMQConfig.CLICK_EXCHANGE, com.affiliate.config.RabbitMQConfig.CLICK_ROUTING_KEY, clickEvent);

        // --- BƯỚC 3: TRẢ VỀ REDIRECT ĐẾN LINK GỐC ---
        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(URI.create(campaign.getUrl()));
        return new ResponseEntity<>(headers, HttpStatus.FOUND); // 302 Redirect
    }

    private String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0];
    }
}
