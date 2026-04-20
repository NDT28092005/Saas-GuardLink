package com.affiliate.service;

import com.affiliate.model.ActionableInsight;
import com.affiliate.model.InsightStatus;
import com.affiliate.repository.ActionableInsightRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationBatcherService {

    private final ActionableInsightRepository insightRepository;
    private final TelegramService telegramService;

    /**
     * Định kỳ gửi thông báo gom nhóm mỗi 30 phút.
     * Chỉ gom các Insight quan trọng (Score >= 75) nhưng chưa đến mức Critical (95).
     */
    @Scheduled(cron = "0 0/30 * * * *")
    public void sendBatchedNotifications() {
        log.info("[NotificationBatcher] Đang gom nhóm cảnh báo để gửi Telegram...");
        
        // Tìm các Insight UNREAD, điểm cao (75 - 94), được sinh ra trong 35 phút qua
        LocalDateTime windowStart = LocalDateTime.now().minusMinutes(35);
        
        List<ActionableInsight> pendingInsights = insightRepository.findAll().stream()
                .filter(i -> i.getStatus() == InsightStatus.UNREAD)
                .filter(i -> i.getImpactScore() >= 75 && i.getImpactScore() < 95)
                .filter(i -> i.getCreatedAt().isAfter(windowStart))
                .collect(Collectors.toList());

        if (pendingInsights.isEmpty()) {
            log.info("[NotificationBatcher] Không có cảnh báo mới cần gom nhóm.");
            return;
        }

        // Nhóm theo User
        Map<Long, List<ActionableInsight>> byUser = pendingInsights.stream()
                .collect(Collectors.groupingBy(i -> i.getUser().getId()));

        for (Map.Entry<Long, List<ActionableInsight>> entry : byUser.entrySet()) {
            List<ActionableInsight> userInsights = entry.getValue();
            int count = userInsights.size();
            
            StringBuilder sb = new StringBuilder();
            sb.append("📊 [BÁO CÁO CẢNH BÁO ĐỊNH KỲ]\n");
            sb.append(String.format("Bạn có %d cảnh báo mới cần chú ý:\n", count));
            
            // Liệt kê tối đa 5 cái tiêu biểu
            for (int i = 0; i < Math.min(5, count); i++) {
                ActionableInsight insight = userInsights.get(i);
                sb.append(String.format("- [%dđ] %s\n", insight.getImpactScore(), insight.getTitle()));
            }
            
            if (count > 5) {
                sb.append(String.format("... và %d cảnh báo khác.\n", count - 5));
            }
            
            sb.append("\n👉 Truy cập Action Center để xử lý ngay!");
            
            telegramService.sendMessage(sb.toString());
        }
    }
}
