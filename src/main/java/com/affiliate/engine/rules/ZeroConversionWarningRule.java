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
public class ZeroConversionWarningRule implements RecommendationRule {

    @Override
    public String getRuleName() {
        return "ZeroConversionWarningRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        
        for (Campaign c : campaigns) {
            // Baseline: Clicks > 500 VÀ 0 Conversions
            if (c.getClicks() > 500 && c.getConversions() == 0) {
                results.add(EngineResult.builder()
                        .campaign(c)
                        .type(InsightType.WARNING)
                        .ruleName(getRuleName())
                        .title("Cảnh báo: 0 Chuyển Đổi")
                        .message("Chiến dịch '" + c.getName() + "' đã nhận được lượng traffic đáng kể (" + c.getClicks() + " clicks) nhưng chưa có bất kỳ đơn hàng nào. Hãy kiểm tra lại link sản phẩm hoặc xem liệu shop/sàn có đang gặp lỗi kỹ thuật không.")
                        .impactScore(65)
                        .build());
            }
        }
        return results;
    }
}
