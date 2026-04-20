package com.affiliate.repository;

import com.affiliate.model.ActionableInsight;
import com.affiliate.model.InsightStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ActionableInsightRepository extends JpaRepository<ActionableInsight, Long> {

    @Query("SELECT a FROM ActionableInsight a WHERE a.user.id = :userId AND a.status = :status ORDER BY a.impactScore DESC, a.createdAt DESC")
    List<ActionableInsight> findActiveInsights(@Param("userId") Long userId, @Param("status") InsightStatus status);

    @Query("SELECT COUNT(a) > 0 FROM ActionableInsight a WHERE a.user.id = :userId AND a.campaign.id = :campaignId AND a.ruleName = :ruleName AND a.status = 'UNREAD'")
    boolean existsActiveInsightForCampaign(
        @Param("userId") Long userId, 
        @Param("campaignId") Long campaignId, 
        @Param("ruleName") String ruleName
    );
    
    @Query("SELECT COUNT(a) > 0 FROM ActionableInsight a WHERE a.user.id = :userId AND a.campaign IS NULL AND a.ruleName = :ruleName AND a.status = 'UNREAD'")
    boolean existsActiveInsightForUser(
        @Param("userId") Long userId, 
        @Param("ruleName") String ruleName
    );
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("DELETE FROM ActionableInsight a WHERE a.user.id = :userId AND a.isDemo = true")
    void deleteByUserIdAndIsDemoTrue(@Param("userId") Long userId);
}
