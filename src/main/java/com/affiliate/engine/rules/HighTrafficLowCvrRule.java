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
public class HighTrafficLowCvrRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "HighTrafficLowCvrRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        
        for (Campaign c : campaigns) {
            // Baseline thực chiến: Clicks > 1000, CVR < 0.5%
            if (c.getClicks() > 1000 && c.getCvr() < 0.5) {
                results.add(EngineResult.builder()
                        .campaign(c)
                        .type(InsightType.WARNING)
                        .ruleName(getRuleName())
                        .title("Cảnh Báo Lãng Phí Traffic")
                        .message("Chiến dịch '" + c.getName() + "' thu về lượng traffic rất lớn (" + c.getClicks() + " clicks) nhưng chuyển đổi cực thấp (" + String.format("%.2f", c.getCvr()) + "%). Bạn nên kiểm tra lại độ khớp của quảng cáo với Landing Page để tránh 'đốt' traffic vô ích.")
                        .impactScore(70)
                        .build());
            }
        }
        return results;
    }
}
