package com.affiliate.engine;

import com.affiliate.model.Campaign;
import com.affiliate.model.InsightType;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EngineResult {
    private Campaign campaign; // nullable for platform-wide insights
    private InsightType type;
    private String ruleName;
    private String title;
    private String message;
    private int impactScore;
}
