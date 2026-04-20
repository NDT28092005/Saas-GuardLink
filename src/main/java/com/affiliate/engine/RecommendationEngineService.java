package com.affiliate.engine;

import com.affiliate.model.ActionableInsight;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightStatus;
import com.affiliate.model.User;
import com.affiliate.repository.ActionableInsightRepository;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.service.TelegramService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationEngineService {

    private final UserRepository userRepository;
    private final CampaignRepository campaignRepository;
    private final ActionableInsightRepository insightRepository;
    private final TelegramService telegramService; // Bổ sung TelegramService
    private final List<RecommendationRule> rules;

    @Scheduled(cron = "0 0/30 * * * *") // Chạy mỗi 30 phút
    public void runBatchEngine() {
        log.info("Starting Recommendation Engine Batch Job at {}", LocalDateTime.now());
        
        List<User> users = userRepository.findAll();
        for (User user : users) {
            processUser(user);
        }
        
        log.info("Finished Recommendation Engine Batch Job.");
    }

    public void processUser(User user) {
        List<Campaign> campaigns = campaignRepository.findAllByUserId(user.getId());
        if (campaigns.isEmpty()) return;

        for (RecommendationRule rule : rules) {
            try {
                List<EngineResult> results = rule.evaluate(user, campaigns);
                
                for (EngineResult res : results) {
                    saveInsightAndNotify(user, res);
                }
            } catch (Exception e) {
                log.error("Rule {} failed for user {}: {}", rule.getRuleName(), user.getId(), e.getMessage());
            }
        }
    }

    private void saveInsightAndNotify(User user, EngineResult res) {
        boolean exists;
        if (res.getCampaign() != null) {
            exists = insightRepository.existsActiveInsightForCampaign(user.getId(), res.getCampaign().getId(), res.getRuleName());
        } else {
            exists = insightRepository.existsActiveInsightForUser(user.getId(), res.getRuleName());
        }

        if (!exists) {
            ActionableInsight insight = ActionableInsight.builder()
                    .user(user)
                    .campaign(res.getCampaign())
                    .type(res.getType())
                    .ruleName(res.getRuleName())
                    .title(res.getTitle())
                    .message(res.getMessage())
                    .impactScore(res.getImpactScore())
                    .status(InsightStatus.UNREAD)
                    .build();
            insightRepository.save(insight);
            log.info("Generated new Insight '{}' with Score {} for User {}", res.getRuleName(), res.getImpactScore(), user.getId());

            // Logic thông báo Hybrid: CRITICAL (>= 95) bắn real-time
            if (res.getImpactScore() >= 95) {
                String campaignName = res.getCampaign() != null ? res.getCampaign().getName() : "Toàn hệ thống";
                telegramService.sendMessage(String.format("🔥 [CRITICAL ALERT] %s\nNguồn: %s\nChi tiết: %s", 
                        res.getTitle(), campaignName, res.getMessage()));
            }
        }
    }
}
