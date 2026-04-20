package com.affiliate.dto;

import com.affiliate.model.Campaign;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsDto {
    private List<PlatformStats> platformStats;
    private List<StatusStats> statusStats;
    private BigDecimal totalRevenue;
    private long totalClicks;
    private double avgCvr;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlatformStats {
        private Campaign.Platform platform;
        private BigDecimal revenue;
        private long clicks;
        private long conversions;
        private double cvr;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusStats {
        private Campaign.LinkStatus status;
        private long count;
    }
}
