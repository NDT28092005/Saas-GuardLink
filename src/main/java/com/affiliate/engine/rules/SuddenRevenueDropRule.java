package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import com.affiliate.repository.ConversionEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class SuddenRevenueDropRule implements RecommendationRule {

    private final ConversionEventRepository conversionEventRepository;

    @Override
    public String getRuleName() {
        return "SuddenRevenueDropRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime threeDaysAgo = now.minusDays(3);
        LocalDateTime sixDaysAgo = now.minusDays(6);

        for (Campaign c : campaigns) {
            // Baseline thực chiến: Clicks 3 ngày qua > 200
            if (c.getClicks() > 200) {
                // Doanh thu 3 ngày gần nhất
                BigDecimal recentRevenue = conversionEventRepository.sumCommissionSince(c.getId(), threeDaysAgo);
                // Doanh thu 3 ngày trước đó (để so sánh)
                BigDecimal previousRevenue = conversionEventRepository.sumCommissionSince(c.getId(), sixDaysAgo)
                        .subtract(recentRevenue);

                if (previousRevenue.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal dropThreshold = previousRevenue.multiply(new BigDecimal("0.5")); // Giảm > 50%
                    
                    if (recentRevenue.compareTo(dropThreshold) < 0) {
                        results.add(EngineResult.builder()
                                .campaign(c)
                                .type(InsightType.URGENT)
                                .ruleName(getRuleName())
                                .title("Cảnh báo: Sụt giảm doanh thu (>50%)")
                                .message("Chiến dịch '" + c.getName() + "' có doanh thu 3 ngày qua sụt giảm nghiêm trọng so với 3 ngày trước đó. Vui lòng kiểm tra lại luồng traffic hoặc link sản phẩm.")
                                .impactScore(90)
                                .build());
                    }
                }
            }
        }
        return results;
    }
}
