package com.affiliate.service;

import com.affiliate.config.RabbitMQConfig;
import com.affiliate.dto.ScraperRequest;
import com.affiliate.model.IngestionJob;
import com.affiliate.model.ThirdPartySession;
import com.affiliate.model.User;
import com.affiliate.repository.IngestionJobRepository;
import com.affiliate.repository.ThirdPartySessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class ShopeeScraperService {

    private final RabbitTemplate rabbitTemplate;
    private final IngestionJobRepository jobRepository;
    private final ThirdPartySessionRepository sessionRepository;

    /**
     * Kích hoạt tiến trình cào dữ liệu bằng cách gửi message vào RabbitMQ.
     */
    @Transactional
    public IngestionJob triggerSync(User user) {
        log.info("[Shopee Scraper] Yêu cầu sync cho user: {}", user.getEmail());

        // 1. Kiểm tra session cookies
        ThirdPartySession session = sessionRepository.findByUserIdAndPlatform(user.getId(), "SHOPEE")
                .orElseThrow(() -> new RuntimeException("Chưa cấu hình Cookies cho Shopee. Vui lòng cập nhật trong phần Cài đặt."));

        if (session.getStatus() == ThirdPartySession.SessionStatus.EXPIRED || 
            session.getStatus() == ThirdPartySession.SessionStatus.CAPTCHA_REQUIRED) {
            throw new RuntimeException("Session Shopee đã hết hạn hoặc yêu cầu CAPTCHA. Vui lòng cập nhật lại Cookies.");
        }

        // 2. Tạo Ingestion Job
        IngestionJob job = IngestionJob.builder()
                .user(user)
                .dataSource(IngestionJob.DataSource.SHOPEE_SCRAPER)
                .status(IngestionJob.JobStatus.PENDING)
                .sourceInfo("Shopee Dashboard Scraper")
                .startedAt(LocalDateTime.now())
                .build();
        job = jobRepository.save(job);

        // 3. Gửi message vào RabbitMQ
        ScraperRequest request = ScraperRequest.builder()
                .userId(user.getId())
                .jobId(job.getId())
                .platform("SHOPEE")
                .build();

        rabbitTemplate.convertAndSend(RabbitMQConfig.SHOPEE_SCRAPER_EXCHANGE, 
                                      RabbitMQConfig.SHOPEE_SCRAPER_ROUTING_KEY, 
                                      request);

        log.info("[Shopee Scraper] Đã gửi message vào hàng đợi. Job ID: {}", job.getId());
        return job;
    }
}
