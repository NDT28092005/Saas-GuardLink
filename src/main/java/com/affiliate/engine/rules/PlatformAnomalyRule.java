package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class PlatformAnomalyRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "PlatformAnomalyRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        
        // Nhóm chiến dịch theo danh mục (Category)
        Map<String, List<Campaign>> byCategory = campaigns.stream()
                .filter(c -> c.getCategory() != null && !c.getCategory().isEmpty())
                .collect(Collectors.groupingBy(c -> c.getCategory().toLowerCase()));

        for (Map.Entry<String, List<Campaign>> entry : byCategory.entrySet()) {
            List<Campaign> categoryCampaigns = entry.getValue();
            
            // Tìm Best và Worst trong cùng Category
            Campaign best = null;
            Campaign worst = null;

            for (Campaign c : categoryCampaigns) {
                // Yêu cầu tập mẫu đủ lớn (vd > 200 click) mới so sánh - Theo baseline chuẩn thực chiến
                if (c.getClicks() > 200) {
                    if (best == null || c.getCvr() > best.getCvr()) best = c;
                    if (worst == null || c.getCvr() < worst.getCvr()) worst = c;
                }
            }

            // Nếu Worst có CVR < 1.5% và Best có CVR > 5.0%, và chúng khác Platform
            if (best != null && worst != null 
                && best.getCvr() >= 5.0 && worst.getCvr() <= 1.5 
                && best.getPlatform() != worst.getPlatform()) {
                
                results.add(EngineResult.builder()
                        .campaign(worst)
                        .type(InsightType.URGENT)
                        .ruleName(getRuleName())
                        .title("Biến Động Nền Tảng (" + entry.getKey() + ")")
                        .message("Bạn đang bị hụt doanh thu! Ngách '" + entry.getKey() + "' trên " + worst.getPlatform() + " có chỉ số cực thấp (" + String.format("%.2f", worst.getCvr()) + "%). Trong khi cùng ngách đó, nền tảng " + best.getPlatform() + " nổ đơn cực tốt (" + String.format("%.2f", best.getCvr()) + "%). Hãy chuyển luồng traffic sang " + best.getPlatform() + " ngay.")
                        .impactScore(95)
                        .build());
            }
        }
        
        return results;
    }
}
