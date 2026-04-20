package com.affiliate.repository;

import com.affiliate.model.ConversionEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConversionEventRepository extends JpaRepository<ConversionEvent, UUID> {

    /** Kiểm tra đơn hàng đã tồn tại chưa (chống trùng postback) */
    boolean existsByOrderId(String orderId);

    Optional<ConversionEvent> findByOrderId(String orderId);

    List<ConversionEvent> findByCampaignIdOrderByCreatedAtDesc(Long campaignId);

    /** Tổng doanh thu APPROVED theo campaign */
    @Query("SELECT COALESCE(SUM(c.commissionAmount), 0) FROM ConversionEvent c WHERE c.campaign.id = :campaignId AND c.status = 'APPROVED'")
    BigDecimal sumApprovedCommissionByCampaignId(@Param("campaignId") Long campaignId);

    @Query("SELECT COUNT(c) FROM ConversionEvent c WHERE c.campaign.id = :campaignId AND c.createdAt >= :startTime")
    long countConversionsSince(@Param("campaignId") Long campaignId, @Param("startTime") java.time.LocalDateTime startTime);

    @Query("SELECT COALESCE(SUM(c.commissionAmount), 0) FROM ConversionEvent c WHERE c.campaign.id = :campaignId AND c.createdAt >= :startTime")
    BigDecimal sumCommissionSince(@Param("campaignId") Long campaignId, @Param("startTime") java.time.LocalDateTime startTime);
}
