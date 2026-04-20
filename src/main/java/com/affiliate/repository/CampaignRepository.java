package com.affiliate.repository;

import com.affiliate.model.Campaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    List<Campaign> findAllByUserId(Long userId);
    
    java.util.Optional<Campaign> findByTrackingSlug(String trackingSlug);

    List<Campaign> findByUserIdAndPlatform(Long userId, Campaign.Platform platform);

    List<Campaign> findByUserIdAndCategory(Long userId, String category);

    List<Campaign> findByUserIdAndLinkStatus(Long userId, Campaign.LinkStatus status);

    List<Campaign> findByUserIdAndNameContainingIgnoreCase(Long userId, String name);

    // Lấy các campaigns cần check link (bất kể user nào)
    @Query("""
            SELECT c FROM Campaign c JOIN FETCH c.user
            WHERE c.linkStatus = 'UNCHECKED'
               OR (c.linkStatus IN ('LIVE', 'DEAD')
                   AND c.lastCheckedAt < :threshold)
            ORDER BY c.lastCheckedAt ASC NULLS FIRST
            """)
    List<Campaign> findCampaignsNeedingLinkCheck(
            @Param("threshold") java.time.LocalDateTime threshold);

    // Aggregate: tổng revenue
    @Query("SELECT COALESCE(SUM(c.revenue), 0) FROM Campaign c WHERE c.user.id = :userId")
    java.math.BigDecimal sumTotalRevenueByUserId(@Param("userId") Long userId);

    // Aggregate: tổng clicks
    @Query("SELECT COALESCE(SUM(c.clicks), 0) FROM Campaign c WHERE c.user.id = :userId")
    Long sumTotalClicksByUserId(@Param("userId") Long userId);

    // Aggregate: tổng conversions
    @Query("SELECT COALESCE(SUM(c.conversions), 0) FROM Campaign c WHERE c.user.id = :userId")
    Long sumTotalConversionsByUserId(@Param("userId") Long userId);

    // Đếm theo link status
    @Query("SELECT COUNT(c) FROM Campaign c WHERE c.user.id = :userId AND c.linkStatus = :status")
    long countByUserIdAndLinkStatus(@Param("userId") Long userId, @Param("status") Campaign.LinkStatus status);

    @Modifying
    @Query("UPDATE Campaign c SET c.clicks = c.clicks + 1 WHERE c.id = :id")
    void incrementClick(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Campaign c SET c.conversions = c.conversions + 1 WHERE c.id = :id")
    void incrementConversion(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Campaign c SET c.revenue = c.revenue + :amount WHERE c.id = :id")
    void addRevenue(@Param("id") Long id, @Param("amount") java.math.BigDecimal amount);

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("DELETE FROM Campaign c WHERE c.user.id = :userId AND c.isDemo = true")
    void deleteByUserIdAndIsDemoTrue(@Param("userId") Long userId);

    // Analytics: Group by platform
    @Query("SELECT c.platform, SUM(c.revenue), SUM(c.clicks), SUM(c.conversions) " +
           "FROM Campaign c WHERE c.user.id = :userId GROUP BY c.platform")
    List<Object[]> getPlatformStats(@Param("userId") Long userId);

    // Analytics: Group by status
    @Query("SELECT c.linkStatus, COUNT(c) FROM Campaign c WHERE c.user.id = :userId GROUP BY c.linkStatus")
    List<Object[]> getStatusStats(@Param("userId") Long userId);
}
