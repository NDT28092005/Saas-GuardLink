package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Component
public class ZombieLinkRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "ZombieLinkRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (Campaign c : campaigns) {
            if (c.getLinkStatus() == Campaign.LinkStatus.LIVE && c.getClicks() == 0) {
                long daysAlive = ChronoUnit.DAYS.between(c.getCreatedAt(), now);
                if (daysAlive >= 30) {
                    results.add(EngineResult.builder()
                            .campaign(c)
                            .type(InsightType.INFO)
                            .ruleName(getRuleName())
                            .title("Zombie Link Phát Hiện")
                            .message("Chiến dịch '" + c.getName() + "' vẫn sống nhưng đã hơn 30 ngày qua không đem lại bất kỳ 1 Click nào. Hãy dọn dẹp hệ thống bằng cách xóa bỏ hoặc cân nhắc đổi kênh quảng bá.")
                            .impactScore(20)
                            .build());
                }
            }
        }
        return results;
    }
}
