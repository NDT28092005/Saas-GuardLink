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
 * Shopee Affiliate API Ingestion Service.
 *
 * Kéo dữ liệu đơn hàng từ Shopee Open Platform.
 * API: https://open-api.affiliate.shopee.vn/graphql (hoặc REST endpoint)
 *
 * Cấu hình trong application.properties:
 *   ingestion.shopee.app-id=YOUR_APP_ID
 *   ingestion.shopee.secret=YOUR_SECRET
 *   ingestion.shopee.enabled=true
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ShopeeIngestionService {

    private final CampaignRepository campaignRepository;
    private final ConversionEventRepository conversionEventRepository;
    private final IngestionJobRepository jobRepository;

    @Value("${ingestion.shopee.app-id:}")
    private String appId;

    @Value("${ingestion.shopee.secret:}")
    private String secret;

    @Value("${ingestion.shopee.enabled:false}")
    private boolean enabled;

    private static final String SHOPEE_API_BASE = "https://open-api.affiliate.shopee.vn";

    /**
     * Tự động đồng bộ mỗi 3 giờ (nếu enabled = true).
     */
    @Scheduled(fixedRate = 10800000) // 3 giờ
    public void scheduledSync() {
        if (!enabled || appId.isEmpty()) {
            return;
        }
        log.info("[Shopee Sync] Bắt đầu kéo dữ liệu...");
        syncOrders(null);
    }

    /**
     * Kéo danh sách đơn hàng commission từ Shopee.
     */
    @Transactional
    public IngestionJob syncOrders(User user) {
        IngestionJob job = IngestionJob.builder()
                .user(user)
                .dataSource(IngestionJob.DataSource.SHOPEE_API)
                .sourceInfo(SHOPEE_API_BASE + "/orders")
                .status(IngestionJob.JobStatus.RUNNING)
                .startedAt(LocalDateTime.now())
                .build();
        job = jobRepository.save(job);

        if (appId == null || appId.isEmpty() || secret == null || secret.isEmpty()) {
            job.setStatus(IngestionJob.JobStatus.FAILED);
            job.setErrorDetails("Shopee API chưa được cấu hình. Cần thêm ingestion.shopee.app-id và ingestion.shopee.secret vào application.properties");
            job.setCompletedAt(LocalDateTime.now());
            return jobRepository.save(job);
        }

        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-App-Id", appId);
            headers.set("X-App-Secret", secret);
            headers.setAccept(List.of(MediaType.APPLICATION_JSON));
            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            // Shopee Affiliate API (format tham khảo)
            long startTime = System.currentTimeMillis() / 1000 - 86400 * 7; // 7 ngày
            long endTime = System.currentTimeMillis() / 1000;
            String url = SHOPEE_API_BASE + "/v2/orders?start_time=" + startTime + "&end_time=" + endTime + "&limit=50";

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();
                List<Map<String, Object>> orders = (List<Map<String, Object>>) body.getOrDefault("orders", List.of());

                int totalRecords = orders.size();
                int successCount = 0;
                List<String> errors = new ArrayList<>();

                for (Map<String, Object> order : orders) {
                    try {
                        processShopeeOrder(order, user);
                        successCount++;
                    } catch (Exception e) {
                        errors.add("Order " + order.get("order_sn") + ": " + e.getMessage());
                    }
                }

                job.setTotalRecords(totalRecords);
                job.setSuccessCount(successCount);
                job.setErrorCount(errors.size());
                job.setErrorDetails(errors.isEmpty() ? null : String.join("\n", errors));
                job.setStatus(IngestionJob.JobStatus.COMPLETED);
            } else {
                job.setStatus(IngestionJob.JobStatus.FAILED);
                job.setErrorDetails("Shopee API trả về HTTP " + response.getStatusCode());
            }

        } catch (Exception e) {
            job.setStatus(IngestionJob.JobStatus.FAILED);
            job.setErrorDetails("Lỗi kết nối Shopee API: " + e.getMessage());
            log.error("[Shopee Sync] Lỗi: {}", e.getMessage());
        }

        job.setCompletedAt(LocalDateTime.now());
        return jobRepository.save(job);
    }

    private void processShopeeOrder(Map<String, Object> order, User user) {
        String orderId = "SHOPEE-" + order.getOrDefault("order_sn", UUID.randomUUID().toString());

        if (conversionEventRepository.existsByOrderId(orderId)) {
            return;
        }

        BigDecimal amount = new BigDecimal(String.valueOf(order.getOrDefault("item_price", "0")));
        BigDecimal commission = new BigDecimal(String.valueOf(order.getOrDefault("estimated_commission", "0")));

        // Tìm Campaign Shopee tương ứng
        List<Campaign> campaigns = campaignRepository.findAllByUserId(user != null ? user.getId() : 0L);
        Campaign campaign = campaigns.stream()
                .filter(c -> c.getPlatform() == Campaign.Platform.OTHER || c.getName().toLowerCase().contains("shopee"))
                .findFirst()
                .orElse(null);

        if (campaign == null) {
            throw new RuntimeException("Không tìm thấy Campaign Shopee trong hệ thống");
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
