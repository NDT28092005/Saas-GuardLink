package com.affiliate.controller;

import com.affiliate.model.IngestionJob;
import com.affiliate.model.ThirdPartySession;
import com.affiliate.model.User;
import com.affiliate.repository.ThirdPartySessionRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.service.ShopeeScraperService;
import com.affiliate.util.EncryptionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/scraper/shopee")
@RequiredArgsConstructor
@Slf4j
public class ShopeeScraperController {

    private final ShopeeScraperService scraperService;
    private final ThirdPartySessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final EncryptionUtil encryptionUtil;

    /**
     * Cập nhật Cookies cho Shopee.
     */
    @PostMapping("/cookies")
    public ResponseEntity<?> updateCookies(@RequestBody Map<String, String> payload) {
        try {
            String cookies = payload.get("cookies");
            if (cookies == null || cookies.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Cookies không được để trống"));
            }

            String email = SecurityContextHolder.getContext().getAuthentication().getName();
            User user = userRepository.findByEmail(email).orElseThrow();

            ThirdPartySession session = sessionRepository.findByUserIdAndPlatform(user.getId(), "SHOPEE")
                    .orElse(ThirdPartySession.builder()
                            .user(user)
                            .platform("SHOPEE")
                            .build());

            session.setEncryptedCookies(encryptionUtil.encrypt(cookies));
            session.setStatus(ThirdPartySession.SessionStatus.VALID);
            session.setLastError(null);
            session.setLastCheckedAt(LocalDateTime.now());
            
            sessionRepository.save(session);
            return ResponseEntity.ok(Map.of("message", "Cập nhật Cookies Shopee thành công!"));
        } catch (Exception e) {
            log.error("Lỗi cập nhật cookies cho shopee: {}", e.getMessage(), e);
            return ResponseEntity.status(500).body(Map.of("error", "Lỗi server: " + e.getMessage()));
        }
    }

    /**
     * Kích hoạt đồng bộ ngay qua Scraper.
     */
    @PostMapping("/sync")
    public ResponseEntity<?> triggerSync() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email).orElseThrow();

        try {
            IngestionJob job = scraperService.triggerSync(user);
            return ResponseEntity.ok(job);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Lấy trạng thái Session hiện tại.
     */
    @GetMapping("/session")
    public ResponseEntity<?> getSessionStatus() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email).orElseThrow();

        return sessionRepository.findByUserIdAndPlatform(user.getId(), "SHOPEE")
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
