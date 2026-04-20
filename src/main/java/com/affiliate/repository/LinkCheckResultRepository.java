package com.affiliate.repository;

import com.affiliate.model.LinkCheckResult;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LinkCheckResultRepository extends JpaRepository<LinkCheckResult, Long> {

    List<LinkCheckResult> findByCampaignIdOrderByCheckedAtDesc(Long campaignId, Pageable pageable);

    List<LinkCheckResult> findByCampaignIdOrderByCheckedAtDesc(Long campaignId);
}
