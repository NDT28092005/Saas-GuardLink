package com.affiliate.dto;

import com.affiliate.model.ActionableInsight;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class InsightDto {
    private Long id;
    private String type;
    private String ruleName;
    private String title;
    private String message;
    private Long campaignId;
    private int impactScore;
    private String status;
    private LocalDateTime createdAt;
    private boolean isDemo;
    
    public static InsightDto from(ActionableInsight insight) {
        return InsightDto.builder()
                .id(insight.getId())
                .type(insight.getType().name())
                .ruleName(insight.getRuleName())
                .title(insight.getTitle())
                .message(insight.getMessage())
                .campaignId(insight.getCampaign() != null ? insight.getCampaign().getId() : null)
                .impactScore(insight.getImpactScore())
                .status(insight.getStatus().name())
                .createdAt(insight.getCreatedAt())
                .isDemo(insight.isDemo())
                .build();
    }
}
