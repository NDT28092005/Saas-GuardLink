package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class HighPotentialRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "HighPotentialRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        
        for (Campaign c : campaigns) {
            // Baseline thực chiến: Clicks >= 200, CVR >= 5.0%
            if (c.getClicks() >= 200 && c.getCvr() >= 5.0) {
                results.add(EngineResult.builder()
                        .campaign(c)
                        .type(InsightType.SCALING)
                        .ruleName(getRuleName())
                        .title("Cơ Hội Scale Vàng")
                        .message("Chiến dịch '" + c.getName() + "' đang có hiệu suất chuyển đổi cực tốt (" + String.format("%.1f", c.getCvr()) + "% CVR với " + c.getConversions() + " sales). Đủ dữ liệu chứng minh đây là Win Campaign. Hãy cân nhắc vít ngân sách Ads vào kênh này!")
                        .impactScore(80)
                        .build());
            }
        }
        return results;
    }
}
