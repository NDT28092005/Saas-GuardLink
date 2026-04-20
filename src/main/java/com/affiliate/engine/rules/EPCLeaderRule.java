package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
public class EPCLeaderRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "EPCLeaderRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        if (campaigns.size() < 3) return results; // Cần ít nhất 3 campaign để so sánh

        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalClicks = 0;

        for (Campaign c : campaigns) {
            totalRevenue = totalRevenue.add(c.getRevenue());
            totalClicks += c.getClicks();
        }

        if (totalClicks < 1000) return results; // Baseline nền tảng

        BigDecimal avgEpc = totalRevenue.divide(new BigDecimal(Math.max(1, totalClicks)), 4, RoundingMode.HALF_UP);

        for (Campaign c : campaigns) {
            if (c.getClicks() > 200) {
                BigDecimal epc = c.getRevenue().divide(new BigDecimal(c.getClicks()), 4, RoundingMode.HALF_UP);
                
                // Nếu EPC cao gấp 2 lần trung bình
                if (epc.compareTo(avgEpc.multiply(new BigDecimal("2"))) > 0) {
                    results.add(EngineResult.builder()
                            .campaign(c)
                            .type(InsightType.INFO)
                            .ruleName(getRuleName())
                            .title("Ngôi sao EPC: Hiệu suất vượt trội")
                            .message("Chiến dịch '" + c.getName() + "' đang có mức EPC (" + epc + ") cao gấp đôi mức trung bình của bạn. Hãy tìm hiểu lý do và áp dụng cách làm này cho các chiến dịch khác.")
                            .impactScore(40)
                            .build());
                }
            }
        }
        return results;
    }
}
