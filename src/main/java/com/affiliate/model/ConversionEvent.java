package com.affiliate.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "conversion_events", indexes = {
    @Index(name = "idx_conv_campaign_time", columnList = "campaign_id, created_at DESC"),
    @Index(name = "idx_conv_order_id", columnList = "order_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    /** Liên kết đến Click nào dẫn đến Conversion này (nullable nếu không xác định) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "click_event_id")
    private ClickEvent clickEvent;

    /** Mã đơn hàng từ phía Merchant (unique để chống trùng) */
    @Column(name = "order_id", unique = true, nullable = false, length = 100)
    private String orderId;

    /** Tổng giá trị đơn hàng */
    @Column(name = "order_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal orderAmount;

    /** Hoa hồng affiliate nhận được */
    @Column(name = "commission_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal commissionAmount;

    /** Trạng thái Conversion */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ConversionStatus status = ConversionStatus.PENDING;

    /** IP khách hàng mua hàng (để đối soát) */
    @Column(name = "customer_ip", length = 50)
    private String customerIp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum ConversionStatus {
        PENDING,    // Chờ xác nhận
        APPROVED,   // Đã duyệt, tính hoa hồng
        REJECTED,   // Bị từ chối (hoàn tiền, gian lận)
        HOLD        // Tạm giữ (chờ hết thời gian hoàn hàng)
    }
}
