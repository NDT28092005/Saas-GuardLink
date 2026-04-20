package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import com.affiliate.repository.ClickEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class RisingStarRule implements RecommendationRule {

    private final ClickEventRepository clickEventRepository;

    @Override
    public String getRuleName() {
        return "RisingStarRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime threeDaysAgo = now.minusDays(3);
        LocalDateTime sixDaysAgo = now.minusDays(6);

        for (Campaign c : campaigns) {
            // Baseline 1: Click 3 ngày qua > 200
            long recentClicks = clickEventRepository.countClicksSince(c.getId(), threeDaysAgo);
            
            if (recentClicks > 200) {
                // Baseline 2: CVR hiện tại > 1.5%
                if (c.getCvr() > 1.5) {
                    // Click 3 ngày trước đó
                    long previousClicks = clickEventRepository.countClicksSince(c.getId(), sixDaysAgo) - recentClicks;
                    
                    if (previousClicks > 0) {
                        double growth = (double) (recentClicks - previousClicks) / previousClicks;
                        
                        // Tăng trưởng > 50%
                        if (growth > 0.5) {
                            results.add(EngineResult.builder()
                                    .campaign(c)
                                    .type(InsightType.SCALING)
                                    .ruleName(getRuleName())
                                    .title("Rising Star: Chiến dịch tăng trưởng nóng")
                                    .message("Chiến dịch '" + c.getName() + "' có lượng click tăng trưởng " + String.format("%.0f", growth * 100) + "% trong 3 ngày qua với CVR ổn định. Đây là thời cơ tốt nhất để scale traffic!")
                                    .impactScore(80)
                                    .build());
                        }
                    }
                }
            }
        }
        return results;
    }
}
