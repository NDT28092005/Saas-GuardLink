package com.affiliate.service;

import com.affiliate.model.PendingNotification;
import com.affiliate.model.User;
import com.affiliate.repository.PendingNotificationRepository;
import com.affiliate.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationManager {

    private final PendingNotificationRepository pendingNotificationRepository;
    private final UserRepository userRepository;
    private final TelegramAlertService telegramAlertService;

    /**
     * Sends an immediate critical alert to the user.
     */
    public void sendCriticalAlert(User user, String campaignName, String issue, String actionRequired) {
        if (user.getTelegramChatId() == null || user.getTelegramChatId().isEmpty()) {
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("🚨 *CRITICAL ALERT* 🚨\n")
          .append("Campaign: ").append(telegramAlertService.escapeMarkdownV2(campaignName)).append("\n")
          .append("Issue: ").append(telegramAlertService.escapeMarkdownV2(issue)).append("\n")
          .append("Action Required: ").append(telegramAlertService.escapeMarkdownV2(actionRequired));

        telegramAlertService.sendMessageAsync(user.getTelegramChatId(), sb.toString());
    }

    /**
     * Queues a non-critical notification to be processed in the next batch.
     */
    @Transactional
    public void queueNotification(User user, String type, String message) {
        PendingNotification notification = PendingNotification.builder()
                .user(user)
                .type(type)
                .message(message)
                .processed(false)
                .build();
        pendingNotificationRepository.save(notification);
    }

    /**
     * Batch job to send impact summaries every 30 minutes.
     * fixedRate = 1800000 ms (30 mins).
     */
    @Scheduled(fixedRate = 1800000)
    @Transactional
    public void processPendingNotifications() {
        log.info("Starting batch process for pending notifications...");

        // Fetch all users who have processed=false notifications
        // A more optimized query could be written, but for simplicity we fetch all users 
        // with configured telegram IDs and get their pending items.
        List<User> usersWithTelegram = userRepository.findAll().stream()
                .filter(u -> u.getTelegramChatId() != null && !u.getTelegramChatId().isEmpty())
                .collect(Collectors.toList());

        for (User user : usersWithTelegram) {
            List<PendingNotification> pending = pendingNotificationRepository.findByUserAndProcessedFalse(user);
            
            if (!pending.isEmpty()) {
                sendSummary(user, pending);
                
                // Mark as processed
                pending.forEach(p -> p.setProcessed(true));
                pendingNotificationRepository.saveAll(pending);
            }
        }
        
        log.info("Batch process for pending notifications completed.");
    }

    private void sendSummary(User user, List<PendingNotification> notifications) {
        StringBuilder sb = new StringBuilder();
        sb.append("🛡 *SYSTEM IMPACT REPORT* 🛡\n")
          .append("Time: ").append(telegramAlertService.escapeMarkdownV2("Last 30 Minutes")).append("\n");

        for (PendingNotification notif : notifications) {
            sb.append("\\- ").append(telegramAlertService.escapeMarkdownV2(notif.getMessage())).append("\n");
        }

        // Just a mock amount for the template
        sb.append("💰 *Estimated Revenue Saved:* ").append(telegramAlertService.escapeMarkdownV2("Calculating...")).append(" VND");

        telegramAlertService.sendMessageAsync(user.getTelegramChatId(), sb.toString());
    }
}
