package com.affiliate.service;

import com.affiliate.dto.CampaignDto;
import com.affiliate.model.Campaign;
import com.affiliate.model.User;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.security.UserDetailsImpl;
import com.affiliate.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CampaignService {

    private final CampaignRepository campaignRepository;
    private final LinkCheckService linkCheckService;
    private final UserRepository userRepository;
    private final CacheManager cacheManager;

    private User getCurrentUser() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    public Long getCurrentUserId() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getId();
    }

    /**
     * Tự động quét và điền Slug cho các chiến dịch cũ bị thiếu dữ liệu khi khởi chạy
     */
    @PostConstruct
    @Transactional
    public void fillMissingSlugs() {
        List<Campaign> all = campaignRepository.findAll();
        long count = 0;
        for (Campaign c : all) {
            boolean changed = false;
            if (c.getTrackingSlug() == null || c.getTrackingSlug().isEmpty()) {
                c.setTrackingSlug(SlugUtil.generate(8));
                changed = true;
            }
            if (c.getPostbackSecretKey() == null || c.getPostbackSecretKey().isEmpty()) {
                c.setPostbackSecretKey(java.util.UUID.randomUUID().toString().replace("-", ""));
                changed = true;
            }
            if (changed) {
                campaignRepository.save(c);
                count++;
            }
        }
        if (count > 0) {
            log.info("Hệ thống đã tự động bổ sung Slug/SecretKey cho {} chiến dịch cũ.", count);
            cacheManager.getCacheNames().forEach(name -> {
                if ("dashboard".equals(name)) cacheManager.getCache(name).clear();
            });
        }
    }

    @CacheEvict(value = "dashboard", key = "#root.target.getCurrentUserId()")
    public Campaign createCampaign(CampaignDto.Request request) {
        User user = getCurrentUser();

        Campaign campaign = Campaign.builder()
                .name(request.getName())
                .url(request.getUrl())
                .platform(request.getPlatform())
                .category(request.getCategory())
                .commissionRate(request.getCommissionRate())
                .clicks(request.getClicks() != null ? request.getClicks() : 0)
                .conversions(request.getConversions() != null ? request.getConversions() : 0)
                .revenue(request.getRevenue() != null ? request.getRevenue() : BigDecimal.ZERO)
                .linkStatus(Campaign.LinkStatus.UNCHECKED)
                .trackingSlug(SlugUtil.generate(8))
                .postbackSecretKey(java.util.UUID.randomUUID().toString().replace("-", ""))
                .user(user)
                .build();

        return campaignRepository.save(campaign);
    }

    @CacheEvict(value = "dashboard", key = "#root.target.getCurrentUserId()")
    public Campaign updateCampaign(Long id, CampaignDto.Request request) {
        Campaign campaign = campaignRepository.findById(id)
                .filter(c -> c.getUser().getId().equals(getCurrentUserId()))
                .orElseThrow(() -> new RuntimeException("Campaign not found or not yours"));

        if (request.getName() != null) campaign.setName(request.getName());
        if (request.getUrl() != null) {
            campaign.setUrl(request.getUrl());
            campaign.setLinkStatus(Campaign.LinkStatus.UNCHECKED); // Reset nếu sửa url
        }
        if (request.getPlatform() != null) campaign.setPlatform(request.getPlatform());
        if (request.getCategory() != null) campaign.setCategory(request.getCategory());
        if (request.getCommissionRate() != null) campaign.setCommissionRate(request.getCommissionRate());
        if (request.getClicks() != null) campaign.setClicks(request.getClicks());
        if (request.getConversions() != null) campaign.setConversions(request.getConversions());
        if (request.getRevenue() != null) campaign.setRevenue(request.getRevenue());

        return campaignRepository.save(campaign);
    }

    @CacheEvict(value = "dashboard", key = "#root.target.getCurrentUserId()")
    public void deleteCampaign(Long id) {
        Campaign campaign = campaignRepository.findById(id)
                .filter(c -> c.getUser().getId().equals(getCurrentUserId()))
                .orElseThrow(() -> new RuntimeException("Campaign not found or not yours"));
        campaignRepository.delete(campaign);
    }

    public List<Campaign> getAllCampaigns() {
        return campaignRepository.findAllByUserId(getCurrentUserId()).stream()
                .sorted((c1, c2) -> Integer.compare(c2.getPerformanceScore(), c1.getPerformanceScore()))
                .collect(Collectors.toList());
    }

    public Campaign getCampaignById(Long id) {
        return campaignRepository.findById(id)
                .filter(c -> c.getUser().getId().equals(getCurrentUserId()))
                .orElseThrow(() -> new RuntimeException("Campaign not found or not yours"));
    }

    @Cacheable(value = "dashboard", key = "#userId")
    public CampaignDto.DashboardSummary getDashboardSummary(Long userId) {
        BigDecimal totalRevenue = campaignRepository.sumTotalRevenueByUserId(userId);
        Long totalClicks = campaignRepository.sumTotalClicksByUserId(userId);
        Long totalConversions = campaignRepository.sumTotalConversionsByUserId(userId);

        double avgCvr = 0.0;
        if (totalClicks != null && totalClicks > 0 && totalConversions != null) {
            avgCvr = (totalConversions.doubleValue() / totalClicks.doubleValue()) * 100;
        }

        long liveLinks = campaignRepository.countByUserIdAndLinkStatus(userId, Campaign.LinkStatus.LIVE);
        long deadLinks = campaignRepository.countByUserIdAndLinkStatus(userId, Campaign.LinkStatus.DEAD);

        List<CampaignDto.Response> topCampaigns = campaignRepository.findAllByUserId(userId).stream()
                .sorted((c1, c2) -> Integer.compare(c2.getPerformanceScore(), c1.getPerformanceScore()))
                .limit(5)
                .map(CampaignDto.Response::from)
                .collect(Collectors.toList());

        return CampaignDto.DashboardSummary.builder()
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .totalClicks(totalClicks != null ? totalClicks : 0L)
                .avgCvr(avgCvr)
                .liveLinkCount((int) liveLinks)
                .deadLinkCount((int) deadLinks)
                .topCampaigns(topCampaigns)
                .build();
    }

    // Advanced Filters
    public List<Campaign> getCampaignsByPlatform(Campaign.Platform platformStr) {
        return campaignRepository.findByUserIdAndPlatform(getCurrentUserId(), platformStr);
    }

    public List<Campaign> getCampaignsByCategory(String category) {
        return campaignRepository.findByUserIdAndCategory(getCurrentUserId(), category);
    }

    public List<Campaign> getCampaignsByStatus(String statusStr) {
        return campaignRepository.findByUserIdAndLinkStatus(getCurrentUserId(), Campaign.LinkStatus.valueOf(statusStr));
    }

    public List<Campaign> searchCampaigns(String name) {
        return campaignRepository.findByUserIdAndNameContainingIgnoreCase(getCurrentUserId(), name);
    }

    // Delete Demo Data
    @CacheEvict(value = "dashboard", key = "#root.target.getCurrentUserId()")
    @Transactional
    public void deleteDemoData(Long userId) {
        campaignRepository.deleteByUserIdAndIsDemoTrue(userId);
        log.info("Đã xóa toàn bộ dữ liệu demo của user {}", userId);
    }

    public com.affiliate.dto.AnalyticsDto getAnalyticsSummary(Long userId) {
        List<Object[]> platformRaw = campaignRepository.getPlatformStats(userId);
        List<Object[]> statusRaw = campaignRepository.getStatusStats(userId);

        List<com.affiliate.dto.AnalyticsDto.PlatformStats> pStats = platformRaw.stream().map(row -> {
            Campaign.Platform p = (Campaign.Platform) row[0];
            BigDecimal rev = (BigDecimal) row[1];
            long clicks = (long) row[2];
            long convs = (long) row[3];
            double cvr = clicks > 0 ? (double) convs / clicks * 100.0 : 0.0;
            return new com.affiliate.dto.AnalyticsDto.PlatformStats(p, rev, clicks, convs, cvr);
        }).collect(java.util.stream.Collectors.toList());

        List<com.affiliate.dto.AnalyticsDto.StatusStats> sStats = statusRaw.stream().map(row -> {
            Campaign.LinkStatus s = (Campaign.LinkStatus) row[0];
            long count = (long) row[1];
            return new com.affiliate.dto.AnalyticsDto.StatusStats(s, count);
        }).collect(java.util.stream.Collectors.toList());

        BigDecimal totalRevenue = campaignRepository.sumTotalRevenueByUserId(userId);
        Long totalClicks = campaignRepository.sumTotalClicksByUserId(userId);
        Long totalConvs = campaignRepository.sumTotalConversionsByUserId(userId);
        double avgCvr = (totalClicks != null && totalClicks > 0) ? (double) totalConvs / totalClicks * 100.0 : 0.0;

        return com.affiliate.dto.AnalyticsDto.builder()
                .platformStats(pStats)
                .statusStats(sStats)
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .totalClicks(totalClicks != null ? totalClicks : 0L)
                .avgCvr(avgCvr)
                .build();
    }

    // Link Health Trigger
    public void checkAllLinksForUser() {
        // Chỉ chọn danh sách campaign của user hiện tại
        List<Campaign> campaigns = campaignRepository.findAllByUserId(getCurrentUserId());
        campaigns.forEach(linkCheckService::checkCampaignLink);
    }
}
