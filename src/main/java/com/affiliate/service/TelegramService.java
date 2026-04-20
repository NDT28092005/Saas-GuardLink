package com.affiliate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
@Slf4j
public class TelegramService {

    @Value("${telegram.bot.token:}")
    private String botToken;

    @Value("${telegram.bot.chat-id:}")
    private String chatId;

    private final RestTemplate restTemplate = new RestTemplate();

    public void sendMessage(String message) {
        if (botToken == null || botToken.isEmpty() || chatId == null || chatId.isEmpty()) {
            log.warn("[Telegram] Chưa cấu hình Bot Token hoặc Chat ID. Tin nhắn không được gửi: {}", message);
            return;
        }

        try {
            String url = String.format("https://api.telegram.org/bot%s/sendMessage?chat_id=%s&text=%s",
                    botToken, chatId, message);
            restTemplate.getForObject(url, String.class);
            log.info("[Telegram] Đã gửi thông báo thành công.");
        } catch (Exception e) {
            log.error("[Telegram] Lỗi khi gửi tin nhắn: {}", e.getMessage());
        }
    }
}
