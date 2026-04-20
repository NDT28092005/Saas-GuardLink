package com.affiliate.service;

import com.affiliate.config.RabbitMQConfig;
import com.affiliate.dto.ClickEventDto;
import com.affiliate.model.Campaign;
import com.affiliate.model.ClickEvent;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.ClickEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClickEventListener {

    private final CampaignRepository campaignRepository;
    private final ClickEventRepository clickEventRepository;
    private final CacheManager cacheManager;

    @RabbitListener(queues = RabbitMQConfig.CLICK_QUEUE)
    @Transactional
    public void processClick(ClickEventDto clickEventDto) {
        log.info("Nhận click event cho tracking slug: {}", clickEventDto.getTrackingSlug());
        
        try {
            campaignRepository.findByTrackingSlug(clickEventDto.getTrackingSlug()).ifPresent(campaign -> {
                // Lưu vết click raw
                ClickEvent clickEvent = ClickEvent.builder()
                        .campaign(campaign)
                        .ipAddress(clickEventDto.getIpAddress())
                        .userAgent(clickEventDto.getUserAgent())
                        .refererUrl(clickEventDto.getRefererUrl())
                        .isUnique(clickEventDto.isUnique())
                        .createdAt(clickEventDto.getTimestamp())
                        .build();
                clickEventRepository.save(clickEvent);

                // Nếu click đến từ IP mới, đếm tăng số lượng UI
                if (clickEventDto.isUnique()) {
                    campaignRepository.incrementClick(campaign.getId());
                }
                
                // Cập nhật lại Cache
                Long userId = campaign.getUser().getId();
                if (cacheManager.getCache("dashboard") != null) {
                    cacheManager.getCache("dashboard").evict(userId);
                }
            });
        } catch (Exception e) {
            log.error("Lỗi khi xử lý message click cho tracking slug {}: {}", clickEventDto.getTrackingSlug(), e.getMessage());
            throw e;
        }
    }
}
