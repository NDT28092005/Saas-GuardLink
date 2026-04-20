package com.affiliate.engine.rules;

import com.affiliate.engine.EngineResult;
import com.affiliate.engine.RecommendationRule;
import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import com.affiliate.model.User;
import com.affiliate.repository.ClickEventRepository;
import com.affiliate.repository.ConversionEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ClickConsistencyRule implements RecommendationRule {

    private final ClickEventRepository clickEventRepository;
    private final ConversionEventRepository conversionEventRepository;

    @Override
    public String getRuleName() {
        return "ClickConsistencyRule";
    }

    @Override
    public List<EngineResult> evaluate(User user, List<Campaign> campaigns) {
        List<EngineResult> results = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime oneDayAgo = now.minusDays(1);
        LocalDateTime twoDaysAgo = now.minusDays(2);

        for (Campaign c : campaigns) {
            long clicksLast24h = clickEventRepository.countClicksSince(c.getId(), oneDayAgo);
            long conversionsLast24h = conversionEventRepository.countConversionsSince(c.getId(), oneDayAgo);

            if (clicksLast24h > 300) {
                long clicksPrevDay = clickEventRepository.countClicksSince(c.getId(), twoDaysAgo) - clicksLast24h;
                
                // Nếu click tăng đột biến (>300%) nhưng 0 đơn hàng trong 24h qua
                if (clicksPrevDay > 0 && (clicksLast24h / clicksPrevDay > 3) && conversionsLast24h == 0) {
                    results.add(EngineResult.builder()
                            .campaign(c)
                            .type(InsightType.WARNING)
                            .ruleName(getRuleName())
                            .title("Bất thường: Click tăng vọt, 0 đơn")
                            .message("Chiến dịch '" + c.getName() + "' vừa có sự bùng nổ traffic bất thường (>300%) trong 24h qua nhưng không mang lại chuyển đổi nào. Có thể đây là traffic ảo hoặc lỗi tracking.")
                            .impactScore(50)
                            .build());
                }
            }
        }
        return results;
    }
}
