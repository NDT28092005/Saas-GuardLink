package com.affiliate.repository;

import com.affiliate.model.ClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface ClickEventRepository extends JpaRepository<ClickEvent, UUID> {
    
    @Query("SELECT COUNT(c) FROM ClickEvent c WHERE c.campaign.id = :campaignId AND c.createdAt >= :startTime")
    long countClicksSince(@Param("campaignId") Long campaignId, @Param("startTime") LocalDateTime startTime);
}
