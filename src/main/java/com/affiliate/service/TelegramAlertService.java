package com.affiliate.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class TelegramAlertService {

    @Value("${telegram.bot.token}")
    private String botToken;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public TelegramAlertService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * Sends an asynchronous message to a Telegram Chat ID.
     * Uses MarkdownV2 parse_mode.
     *
     * @param chatId  The destination chat ID
     * @param message The MarkdownV2 formatted message
     */
    @Async
    public void sendMessageAsync(String chatId, String message) {
        if (botToken == null || botToken.isEmpty()) {
            log.warn("Telegram bot token is not configured. Skipping message.");
            return;
        }

        if (chatId == null || chatId.isEmpty()) {
            log.warn("No Telegram Chat ID provided. Skipping message.");
            return;
        }

        try {
            String apiUrl = "https://api.telegram.org/bot" + botToken + "/sendMessage";

            Map<String, Object> payload = new HashMap<>();
            payload.put("chat_id", chatId);
            payload.put("text", message);
            payload.put("parse_mode", "MarkdownV2");

            String jsonPayload = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .thenAccept(response -> {
                        if (response.statusCode() == 200) {
                            log.info("Telegram notification sent successfully to {}", chatId);
                        } else if (response.statusCode() == 429) {
                            log.warn("Telegram API Rate Limit Exceeded (429) for chat {}: {}", chatId, response.body());
                        } else {
                            log.error("Failed to send Telegram notification. Status {}: {}", response.statusCode(), response.body());
                        }
                    })
                    .exceptionally(ex -> {
                        log.error("Exception while sending Telegram notification to {}: {}", chatId, ex.getMessage());
                        return null;
                    });

        } catch (Exception e) {
            log.error("Error building Telegram request: ", e);
        }
    }

    /**
     * Helper to escape strings for Telegram MarkdownV2 format.
     */
    public String escapeMarkdownV2(String text) {
        if (text == null) return "";
        // MarkdownV2 requires escaping: _ * [ ] ( ) ~ ` > # + - = | { } . !
        // We will escape all of them except * which we might use for bolding if we allow it pre-escaped.
        // Wait, the safest is to escape everything except what we explicitly format.
        // Since this is a utility for user content or values:
        String[] characters = {"_", "*", "[", "]", "(", ")", "~", "`", ">", "#", "+", "-", "=", "|", "{", "}", ".", "!"};
        for (String c : characters) {
            text = text.replace(c, "\\" + c);
        }
        return text;
    }
}
