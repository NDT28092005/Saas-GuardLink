package com.affiliate.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "campaigns")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Campaign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Platform platform;

    @Column(nullable = false)
    private String category;

    // Hoa hồng (%)
    @Column(nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal commissionRate = BigDecimal.ZERO;

    // Metrics
    @Column(nullable = false)
    @Builder.Default
    private Long clicks = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long conversions = 0L;

    @Column(nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal revenue = BigDecimal.ZERO;

    // Link health
    @Enumerated(EnumType.STRING)
    @Column(name = "link_status")
    @Builder.Default
    private LinkStatus linkStatus = LinkStatus.UNCHECKED;

    @Column(name = "tracking_slug", unique = true, length = 20)
    private String trackingSlug;

    /** Secret key dùng cho HMAC Signature xác thực Postback. Sinh tự động khi tạo Campaign. */
    @Column(name = "postback_secret_key", length = 64)
    private String postbackSecretKey;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(length = 512)
    private String lastCheckError;

    // Audit
    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean isDemo = false;

    // ----------------------------------------------------------------
    // Business logic
    // ----------------------------------------------------------------

    /**
     * CVR = conversions / clicks * 100
     */
    public double getCvr() {
        if (clicks == null || clicks == 0) return 0.0;
        return (double) conversions / clicks * 100.0;
    }

    /**
     * Revenue per click
     */
    public double getRevenuePerClick() {
        if (clicks == null || clicks == 0) return 0.0;
        return revenue.doubleValue() / clicks;
    }

    /**
     * Performance Score (0-99)
     * Formula: CVR*5 + revenuePerClick*2 + commissionRate*0.3
     */
    public int getPerformanceScore() {
        double score = getCvr() * 5
                + getRevenuePerClick() * 2
                + commissionRate.doubleValue() * 0.3;
        return (int) Math.min(99, Math.max(0, Math.round(score)));
    }

    public ScoreLevel getScoreLevel() {
        int score = getPerformanceScore();
        if (score >= 60) return ScoreLevel.HIGH;
        if (score >= 30) return ScoreLevel.MEDIUM;
        return ScoreLevel.LOW;
    }

    // ----------------------------------------------------------------
    // Enums
    // ----------------------------------------------------------------

    public enum Platform {
        SHOPEE, TIKTOK, LAZADA, ACCESSTRADE, OTHER
    }

    public enum LinkStatus {
        UNCHECKED, CHECKING, LIVE, DEAD
    }

    public enum ScoreLevel {
        HIGH, MEDIUM, LOW
    }
}
