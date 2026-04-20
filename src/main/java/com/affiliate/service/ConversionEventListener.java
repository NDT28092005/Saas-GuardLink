package com.affiliate.service;

import com.affiliate.config.RabbitMQConfig;
import com.affiliate.dto.ConversionEventDto;
import com.affiliate.model.Campaign;
import com.affiliate.model.ConversionEvent;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.ConversionEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Worker bất đồng bộ xử lý Conversion Events từ RabbitMQ.
 * 
 * Luồng:
 * 1. Lấy message ConversionEventDto từ conversion-queue.
 * 2. Tra cứu Campaign qua trackingSlug.
 * 3. Tính commission (nếu Merchant không truyền sẵn -> dùng commissionRate của Campaign).
 * 4. Lưu ConversionEvent vào DB.
 * 5. Cập nhật Campaign metrics: conversions + 1, revenue += commission.
 * 6. Evict cache Dashboard.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConversionEventListener {

    private final CampaignRepository campaignRepository;
    private final ConversionEventRepository conversionEventRepository;
    private final CacheManager cacheManager;

    @RabbitListener(queues = RabbitMQConfig.CONVERSION_QUEUE)
    @Transactional
    public void processConversion(ConversionEventDto dto) {
        log.info("Nhận conversion event: slug={}, order_id={}", dto.getTrackingSlug(), dto.getOrderId());

        try {
            // Chống trùng lần hai (race condition giữa 2 message cùng order)
            if (conversionEventRepository.existsByOrderId(dto.getOrderId())) {
                log.warn("Conversion trùng lặp bỏ qua tại Worker: order_id={}", dto.getOrderId());
                return;
            }

            campaignRepository.findByTrackingSlug(dto.getTrackingSlug()).ifPresentOrElse(campaign -> {
                // Tính hoa hồng: ưu tiên giá trị Merchant truyền, fallback sang tự tính
                BigDecimal commission = dto.getCommissionAmount();
                if (commission == null || commission.compareTo(BigDecimal.ZERO) <= 0) {
                    // commissionRate là %, vd: 10.0 => 10%
                    commission = dto.getOrderAmount()
                            .multiply(campaign.getCommissionRate())
                            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                }

                // Persist ConversionEvent
                ConversionEvent event = ConversionEvent.builder()
                        .campaign(campaign)
                        .orderId(dto.getOrderId())
                        .orderAmount(dto.getOrderAmount())
                        .commissionAmount(commission)
                        .customerIp(dto.getCustomerIp())
                        .status(ConversionEvent.ConversionStatus.APPROVED) // Auto-approve cho demo
                        .build();
                conversionEventRepository.save(event);

                // Cập nhật Campaign metrics
                campaignRepository.incrementConversion(campaign.getId());
                campaignRepository.addRevenue(campaign.getId(), commission);

                // Evict cache
                Long userId = campaign.getUser().getId();
                if (cacheManager.getCache("dashboard") != null) {
                    cacheManager.getCache("dashboard").evict(userId);
                }

                log.info("Conversion xử lý thành công: campaign={}, commission={}", campaign.getName(), commission);

            }, () -> log.error("Không tìm thấy campaign với slug: {}", dto.getTrackingSlug()));

        } catch (Exception e) {
            log.error("Lỗi xử lý conversion event: {}", e.getMessage());
            throw e;
        }
    }
}
