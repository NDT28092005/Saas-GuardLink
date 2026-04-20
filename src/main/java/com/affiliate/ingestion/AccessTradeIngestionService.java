package com.affiliate.ingestion;

import com.affiliate.model.Campaign;
import com.affiliate.model.ConversionEvent;
import com.affiliate.model.IngestionJob;
import com.affiliate.model.User;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.ConversionEventRepository;
import com.affiliate.repository.IngestionJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * AccessTrade API Ingestion Service.
 *
 * Kéo dữ liệu Conversion từ AccessTrade API về hệ thống.
 * AccessTrade API: https://api.accesstrade.vn/v1/conversions
 *
 * Cấu hình trong application.properties:
 *   ingestion.accesstrade.api-key=YOUR_KEY
 *   ingestion.accesstrade.enabled=true
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccessTradeIngestionService {

    private final CampaignRepository campaignRepository;
    private final ConversionEventRepository conversionEventRepository;
    private final IngestionJobRepository jobRepository;

    @Value("${ingestion.accesstrade.api-key:}")
    private String apiKey;

    @Value("${ingestion.accesstrade.enabled:false}")
    private boolean enabled;

    private static final String AT_API_BASE = "https://api.accesstrade.vn/v1";

    /**
     * Tự động đồng bộ mỗi 2 giờ (nếu enabled = true).
     */
    @Scheduled(fixedRate = 7200000) // 2 giờ
    public void scheduledSync() {
        if (!enabled || apiKey.isEmpty()) {
            return;
        }
        log.info("[AccessTrade Sync] Bắt đầu kéo dữ liệu...");
        // Trong production, cần lấy user từ config hoặc mapping table
        // Ở đây demo với logic placeholder
        syncConversions(null);
    }

    /**
     * Kéo Conversion data từ AccessTrade.
     * API: GET /v1/conversions?since=YYYY-MM-DD&limit=100
     * Header: Authorization: Token {api_key}
     */
    @Transactional
    public IngestionJob syncConversions(User user) {
        IngestionJob job = IngestionJob.builder()
                .user(user)
                .dataSource(IngestionJob.DataSource.ACCESSTRADE_API)
                .sourceInfo(AT_API_BASE + "/conversions")
                .status(IngestionJob.JobStatus.RUNNING)
                .startedAt(LocalDateTime.now())
                .build();
        job = jobRepository.save(job);

        if (apiKey == null || apiKey.isEmpty()) {
            job.setStatus(IngestionJob.JobStatus.FAILED);
            job.setErrorDetails("AccessTrade API Key chưa được cấu hình. Hãy thêm ingestion.accesstrade.api-key vào application.properties");
            job.setCompletedAt(LocalDateTime.now());
            return jobRepository.save(job);
        }

        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Token " + apiKey);
            headers.setAccept(List.of(MediaType.APPLICATION_JSON));
            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            // Kéo conversions 7 ngày gần đây
            String since = LocalDateTime.now().minusDays(7).toLocalDate().toString();
            String url = AT_API_BASE + "/conversions?since=" + since + "&limit=100";

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();
                List<Map<String, Object>> conversions = (List<Map<String, Object>>) body.getOrDefault("data", List.of());

                int totalRecords = conversions.size();
                int successCount = 0;
                List<String> errors = new ArrayList<>();

                for (Map<String, Object> conv : conversions) {
                    try {
                        processAccessTradeConversion(conv, user);
                        successCount++;
                    } catch (Exception e) {
                        errors.add("Order " + conv.get("conversion_id") + ": " + e.getMessage());
                    }
                }

                job.setTotalRecords(totalRecords);
                job.setSuccessCount(successCount);
                job.setErrorCount(errors.size());
                job.setErrorDetails(errors.isEmpty() ? null : String.join("\n", errors));
                job.setStatus(IngestionJob.JobStatus.COMPLETED);
            } else {
                job.setStatus(IngestionJob.JobStatus.FAILED);
                job.setErrorDetails("API trả về HTTP " + response.getStatusCode());
            }

        } catch (Exception e) {
            job.setStatus(IngestionJob.JobStatus.FAILED);
            job.setErrorDetails("Lỗi kết nối AccessTrade API: " + e.getMessage());
            log.error("[AccessTrade Sync] Lỗi: {}", e.getMessage());
        }

        job.setCompletedAt(LocalDateTime.now());
        return jobRepository.save(job);
    }

    private void processAccessTradeConversion(Map<String, Object> conv, User user) {
        String orderId = "AT-" + conv.getOrDefault("conversion_id", UUID.randomUUID().toString());

        // Chống trùng
        if (conversionEventRepository.existsByOrderId(orderId)) {
            return;
        }

        String campaignName = (String) conv.getOrDefault("campaign_name", "");
        BigDecimal amount = new BigDecimal(String.valueOf(conv.getOrDefault("transaction_value", "0")));
        BigDecimal commission = new BigDecimal(String.valueOf(conv.getOrDefault("commission", "0")));

        // Tìm Campaign tương ứng theo tên (hoặc tạo mới nếu chưa có)
        List<Campaign> campaigns = campaignRepository.findAllByUserId(user != null ? user.getId() : 0L);
        Campaign campaign = campaigns.stream()
                .filter(c -> c.getName().equalsIgnoreCase(campaignName))
                .findFirst()
                .orElse(null);

        if (campaign == null) {
            log.warn("[AccessTrade] Không tìm thấy campaign '{}', bỏ qua conversion {}", campaignName, orderId);
            throw new RuntimeException("Campaign '" + campaignName + "' không tồn tại trong hệ thống");
        }

        ConversionEvent event = ConversionEvent.builder()
                .campaign(campaign)
                .orderId(orderId)
                .orderAmount(amount)
                .commissionAmount(commission)
                .status(ConversionEvent.ConversionStatus.APPROVED)
                .build();
        conversionEventRepository.save(event);

        campaignRepository.incrementConversion(campaign.getId());
        campaignRepository.addRevenue(campaign.getId(), commission);
    }
}
