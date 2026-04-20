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
public class DeadLinkRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "DeadLinkRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        
        for (Campaign c : campaigns) {
            if (c.getLinkStatus() == Campaign.LinkStatus.DEAD) {
                results.add(EngineResult.builder()
                        .campaign(c)
                        .type(InsightType.URGENT)
                        .ruleName(getRuleName())
                        .title("Link Affiliate Đã Chết")
                        .message("Chiến dịch '" + c.getName() + "' không thể truy cập (HTTP Lỗi hoặc Timeout). Bạn đang mất tiền oan vì traffic đổ vào link hỏng. Hãy cập nhật URL mới lập tức!")
                        .impactScore(95)
                        .build());
            }
        }
        return results;
    }
}
