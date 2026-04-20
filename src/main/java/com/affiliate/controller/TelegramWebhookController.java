package com.affiliate.controller;

import com.affiliate.model.User;
import com.affiliate.repository.UserRepository;
import com.affiliate.service.TelegramAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/telegram")
@RequiredArgsConstructor
@Slf4j
public class TelegramWebhookController {

    private final UserRepository userRepository;
    private final TelegramAlertService telegramAlertService;

    @Value("${telegram.bot.username:}")
    private String botUsername;

    /**
     * Endpoint for UI to get the deep link configuration.
     * Method 1: Auto-Connect (Deep link)
     */
    @GetMapping("/connect-link")
    @Transactional
    public ResponseEntity<?> getConnectLink() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        // Generate a new connect token if one doesn't exist
        String token = UUID.randomUUID().toString().replace("-", "");
        user.setTelegramConnectToken(token);
        userRepository.save(user);

        String botUrl = "https://t.me/" + botUsername + "?start=" + token;
        
        return ResponseEntity.ok(Map.of(
            "url", botUrl,
            "status", user.getTelegramChatId() != null ? "CONNECTED" : "DISCONNECTED"
        ));
    }

    /**
     * Method 2: Manual Connect via Frontend UI Input
     */
    @PostMapping("/manual-connect")
    @Transactional
    public ResponseEntity<?> manualConnect(@RequestBody Map<String, String> request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }

        String chatId = request.get("chatId");
        if (chatId == null || chatId.isEmpty() || !chatId.matches("^-?\\d+$")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid Chat ID format"));
        }

        user.setTelegramChatId(chatId);
        userRepository.save(user);

        telegramAlertService.sendMessageAsync(chatId, "✅ *Thao tác thành công\\!*\n" + 
            "Tài khoản của bạn đã được liên kết thủ công với hệ thống cảnh báo AffiliSaaS\\.");

        return ResponseEntity.ok(Map.of("success", true, "chatId", chatId));
    }

    /**
     * Webhook to receive incoming messages from Telegram.
     * Publicly accessible, triggered when a user clicks 'Start' on the deep link.
     */
    @PostMapping("/webhook")
    @Transactional
    public ResponseEntity<?> handleWebhook(@RequestBody Map<String, Object> payload) {
        try {
            if (!payload.containsKey("message")) {
                return ResponseEntity.ok().build();
            }

            Map<String, Object> messageParams = (Map<String, Object>) payload.get("message");
            if (!messageParams.containsKey("text") || !messageParams.containsKey("chat")) {
                return ResponseEntity.ok().build();
            }

            String text = (String) messageParams.get("text");
            Map<String, Object> chatParams = (Map<String, Object>) messageParams.get("chat");
            String chatId = String.valueOf(chatParams.get("id"));

            // Check if it's a "/start {token}" command
            if (text.startsWith("/start ")) {
                String token = text.substring(7).trim();

                User user = userRepository.findByTelegramConnectToken(token).orElse(null);
                if (user != null) {
                    user.setTelegramChatId(chatId);
                    user.setTelegramConnectToken(null); // Invalidate token after use
                    userRepository.save(user);

                    telegramAlertService.sendMessageAsync(chatId, "✅ *Liên kết thành công\\!*\n" + 
                        "Hệ thống tự động sẽ bắt đầu gửi thông báo về doanh thu cho bạn tại kênh này\\.");
                } else {
                    telegramAlertService.sendMessageAsync(chatId, "❌ *Lỗi Liên Kết*\nToken không hợp lệ hoặc đã hết hạn\\.");
                }
            } else if (text.startsWith("/myid")) {
                telegramAlertService.sendMessageAsync(chatId, "Chat ID của bạn là: `" + chatId + "`");
            }
        } catch (Exception e) {
            log.error("Error processing telegram webhook payload:", e);
        }

        // Telegram expects 200 OK
        return ResponseEntity.ok().build();
    }
}
