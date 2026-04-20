package com.affiliate.dto;

import com.affiliate.model.Campaign;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CampaignDto {

    // ----------------------------------------------------------------
    // Request: tạo / cập nhật campaign
    // ----------------------------------------------------------------
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Request {

        @NotBlank(message = "Tên campaign không được để trống")
        @Size(max = 200, message = "Tên tối đa 200 ký tự")
        private String name;

        @NotBlank(message = "URL không được để trống")
        @Size(max = 2000, message = "URL tối đa 2000 ký tự")
        private String url;

        @NotNull(message = "Platform không được để trống")
        private Campaign.Platform platform;

        @NotBlank(message = "Danh mục không được để trống")
        private String category;

        @NotNull
        @DecimalMin(value = "0.0", message = "Hoa hồng phải >= 0")
        @DecimalMax(value = "100.0", message = "Hoa hồng phải <= 100")
        @Builder.Default
        private BigDecimal commissionRate = BigDecimal.ZERO;

        @Min(value = 0, message = "Clicks phải >= 0")
        @Builder.Default
        private Long clicks = 0L;

        @Min(value = 0, message = "Conversions phải >= 0")
        @Builder.Default
        private Long conversions = 0L;

        @DecimalMin(value = "0.0", message = "Revenue phải >= 0")
        @Builder.Default
        private BigDecimal revenue = BigDecimal.ZERO;
    }

    // ----------------------------------------------------------------
    // Response: trả về client
    // ----------------------------------------------------------------
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Response {
        private Long id;
        private String name;
        private String url;
        private Campaign.Platform platform;
        private String category;
        private BigDecimal commissionRate;
        private Long clicks;
        private Long conversions;
        private BigDecimal revenue;
        private double cvr;
        private double revenuePerClick;
        private int performanceScore;
        private Campaign.ScoreLevel scoreLevel;
        private Campaign.LinkStatus linkStatus;
        private LocalDateTime lastCheckedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private String trackingSlug;
        private String postbackSecretKey;
        private boolean isDemo;

        public static Response from(Campaign c) {
            return Response.builder()
                    .id(c.getId())
                    .name(c.getName())
                    .url(c.getUrl())
                    .platform(c.getPlatform())
                    .category(c.getCategory())
                    .commissionRate(c.getCommissionRate())
                    .clicks(c.getClicks())
                    .conversions(c.getConversions())
                    .revenue(c.getRevenue())
                    .cvr(Math.round(c.getCvr() * 100.0) / 100.0)
                    .revenuePerClick(Math.round(c.getRevenuePerClick() * 10000.0) / 10000.0)
                    .performanceScore(c.getPerformanceScore())
                    .scoreLevel(c.getScoreLevel())
                    .linkStatus(c.getLinkStatus())
                    .lastCheckedAt(c.getLastCheckedAt())
                    .createdAt(c.getCreatedAt())
                    .updatedAt(c.getUpdatedAt())
                    .trackingSlug(c.getTrackingSlug())
                    .postbackSecretKey(c.getPostbackSecretKey())
                    .isDemo(c.isDemo())
                    .build();
        }
    }

    // ----------------------------------------------------------------
    // Dashboard summary
    // ----------------------------------------------------------------
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DashboardSummary {
        private int totalCampaigns;
        private BigDecimal totalRevenue;
        private long totalClicks;
        private long totalConversions;
        private double avgCvr;
        private int liveLinkCount;
        private int deadLinkCount;
        private int uncheckedLinkCount;
        private java.util.List<Response> topCampaigns;
    }
}
