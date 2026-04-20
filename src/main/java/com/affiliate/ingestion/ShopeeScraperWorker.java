package com.affiliate.ingestion;

import com.affiliate.config.RabbitMQConfig;
import com.affiliate.dto.ScraperRequest;
import com.affiliate.model.*;
import com.affiliate.repository.*;
import com.affiliate.service.IngestionJobService;
import com.affiliate.service.TelegramService;
import com.affiliate.util.EncryptionUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitUntilState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Component
@Profile("worker")
@RequiredArgsConstructor
@Slf4j
public class ShopeeScraperWorker {

    private final IngestionJobRepository jobRepository;
    private final IngestionJobService ingestionJobService;
    private final ThirdPartySessionRepository sessionRepository;
    private final CampaignRepository campaignRepository;
    private final ConversionEventRepository conversionEventRepository;
    private final UserRepository userRepository;
    private final TelegramService telegramService;
    private final EncryptionUtil encryptionUtil;
    private final ObjectMapper objectMapper;

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";

    /**
     * Lắng nghe message từ hàng đợi Shopee Scraper.
     */
    @RabbitListener(queues = RabbitMQConfig.SHOPEE_SCRAPER_QUEUE)
    public void processScraperRequest(ScraperRequest request) {
        log.info("[Worker] Bắt đầu xử lý Job ID: {} cho User ID: {}", request.getJobId(), request.getUserId());
        
        ingestionJobService.updateStatus(request.getJobId(), IngestionJob.JobStatus.RUNNING, null);

        User user = userRepository.findById(request.getUserId()).orElse(null);
        if (user == null) {
            log.error("[Worker] Không tìm thấy User ID: {}", request.getUserId());
            ingestionJobService.updateStatus(request.getJobId(), IngestionJob.JobStatus.FAILED, "User not found");
            return;
        }

        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                    .setHeadless(true));
            
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setUserAgent(USER_AGENT)
                    .setViewportSize(1920, 1080));

            // 1. Nạp Cookies
            ThirdPartySession session = sessionRepository.findByUserIdAndPlatform(request.getUserId(), "SHOPEE")
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy session"));
            
            String decodedCookies = encryptionUtil.decrypt(session.getEncryptedCookies());
            injectCookies(context, decodedCookies);

            Page page = context.newPage();
            
            // 2. Network Interception
            List<JsonNode> orderDataNodes = new ArrayList<>();
            page.onResponse(response -> {
                if (response.url().contains("api/v2/orders") || response.url().contains("graphql")) {
                    try {
                        String body = response.text();
                        JsonNode node = objectMapper.readTree(body);
                        if (node.has("data") || node.has("orders")) {
                            orderDataNodes.add(node);
                        }
                    } catch (Exception e) {
                        // ignore parse errors
                    }
                }
            });

            // 3. Điều hướng & Chờ đợi
            log.info("[Worker] Đang truy cập Shopee Dashboard...");
            try {
                page.navigate("https://affiliate.shopee.vn/dashboard", new Page.NavigateOptions()
                        .setWaitUntil(WaitUntilState.NETWORKIDLE)
                        .setTimeout(60000));
            } catch (Exception e) {
                log.warn("[Worker] Navigate timeout, cố gắng tiếp tục: {}", e.getMessage());
            }
            
            // Kiểm tra CAPTCHA hoặc 401
            if (page.url().contains("login") || page.locator("text=CAPTCHA").isVisible() || page.locator("text=Đăng nhập").isVisible()) {
                handleAuthFailure(page, session, user, "Dính CAPTCHA hoặc Cookie hết hạn (401)");
                ingestionJobService.updateStatus(request.getJobId(), IngestionJob.JobStatus.FAILED, "Session Expired or CAPTCHA detected at " + page.url());
                return;
            }

            // 4. Xử lý Phân trang (Auto-Pagination)
            boolean hasNextPage = true;
            int pagesScanned = 0;
            while (hasNextPage && pagesScanned < 10) {
                log.info("[Worker] Đang quét trang đơn hàng {}", pagesScanned + 1);
                page.mouse().wheel(0, 2000);
                page.waitForTimeout(3000); 
                
                Locator nextBtn = page.locator("button.next-page-btn, .shopee-button-next, .ant-pagination-next:not(.ant-pagination-disabled)");
                if (nextBtn.first().isVisible() && nextBtn.first().isEnabled()) {
                    nextBtn.first().click();
                    page.waitForLoadState(LoadState.NETWORKIDLE);
                } else {
                    hasNextPage = false;
                }
                pagesScanned++;
            }

            // 5. Transform & Save Data
            processExtractedData(orderDataNodes, request.getJobId(), user);

            ingestionJobService.updateStatus(request.getJobId(), IngestionJob.JobStatus.COMPLETED, null);
            log.info("[Worker] Hoàn thành Job ID: {}", request.getJobId());

        } catch (Exception e) {
            log.error("[Worker] Lỗi thực thi Scraper: {}", e.getMessage(), e);
            ingestionJobService.updateStatus(request.getJobId(), IngestionJob.JobStatus.FAILED, e.getMessage());
        }
    }

    private void injectCookies(BrowserContext context, String cookieData) {
        try {
            List<com.microsoft.playwright.options.Cookie> playwrightCookies = new ArrayList<>();
            String trimmedData = cookieData.trim();
            
            if (trimmedData.startsWith("[") && trimmedData.endsWith("]")) {
                JsonNode cookiesNode = objectMapper.readTree(trimmedData);
                if (cookiesNode.isArray()) {
                    for (JsonNode c : cookiesNode) {
                        playwrightCookies.add(new com.microsoft.playwright.options.Cookie(c.get("name").asText(), c.get("value").asText())
                                .setDomain(c.has("domain") ? c.get("domain").asText() : ".shopee.vn")
                                .setPath("/"));
                    }
                }
            } else {
                String[] pairs = trimmedData.split(";");
                for (String pair : pairs) {
                    int firstEqual = pair.indexOf('=');
                    if (firstEqual > 0) {
                        String name = pair.substring(0, firstEqual).trim();
                        String value = pair.substring(firstEqual + 1).trim();
                        if (!name.isEmpty()) {
                            playwrightCookies.add(new com.microsoft.playwright.options.Cookie(name, value)
                                    .setDomain(".shopee.vn")
                                    .setPath("/"));
                        }
                    }
                }
            }
            context.addCookies(playwrightCookies);
            log.info("[Worker] Đã nạp thành công {} cookies.", playwrightCookies.size());
        } catch (Exception e) {
            log.error("Lỗi nạp cookies: {}", e.getMessage());
        }
    }

    private void handleAuthFailure(Page page, ThirdPartySession session, User user, String reason) {
        String url = page.url();
        log.warn("[Worker] XÁC THỰC THẤT BẠI tại URL: {}. Lý do: {}", url, reason);
        
        // Chụp ảnh màn hình để chẩn đoán (lưu vào thư mục target)
        try {
            String screenshotPath = "target/scraper_error_" + System.currentTimeMillis() + ".png";
            page.screenshot(new Page.ScreenshotOptions().setPath(java.nio.file.Paths.get(screenshotPath)));
            log.info("[Worker] Đã chụp ảnh màn hình lỗi tại: {}", screenshotPath);
        } catch (Exception e) {
            log.error("Không thể chụp ảnh màn hình: {}", e.getMessage());
        }

        session.setStatus(ThirdPartySession.SessionStatus.EXPIRED);
        session.setLastError(reason + " (URL: " + url + ")");
        session.setLastCheckedAt(LocalDateTime.now());
        sessionRepository.save(session);
        
        telegramService.sendMessage("🚨 [CẢNH BÁO SHOPEE] Tài khoản " + user.getEmail() + 
                " gặp lỗi xác thực tại Shopee. Vui lòng kiểm tra Dashboard hệ thống để xem chi tiết!");
    }

    @Transactional
    protected void processExtractedData(List<JsonNode> dataNodes, Long jobId, User user) {
        int count = 0;
        
        Campaign campaign = campaignRepository.findAllByUserId(user.getId()).stream()
                .filter(c -> c.getName().toLowerCase().contains("shopee"))
                .findFirst()
                .orElseGet(() -> {
                    log.info("[Worker] Không tìm thấy chiến dịch Shopee, tự động tạo mới...");
                    Campaign newCampaign = Campaign.builder()
                            .user(user)
                            .name("Shopee Scraper Campaign")
                            .url("https://affiliate.shopee.vn")
                            .platform(Campaign.Platform.SHOPEE)
                            .category("Scraper")
                            .commissionRate(BigDecimal.ZERO)
                            .build();
                    return campaignRepository.save(newCampaign);
                });

        for (JsonNode node : dataNodes) {
            JsonNode orders = node.has("orders") ? node.get("orders") : (node.has("data") ? node.get("data").get("orders") : null);
            if (orders == null || !orders.isArray()) continue;

            for (JsonNode order : orders) {
                try {
                    String orderSn = order.get("order_sn").asText();
                    String orderId = "SHOPEE-SCRAPER-" + orderSn;

                    if (conversionEventRepository.existsByOrderId(orderId)) continue;

                    BigDecimal amount = new BigDecimal(order.path("total_price").asText("0"));
                    BigDecimal commission = new BigDecimal(order.path("estimated_commission").asText("0"));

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
                    
                    count++;
                } catch (Exception e) {
                    log.error("Lỗi dòng đơn hàng: {}", e.getMessage());
                }
            }
        }
        ingestionJobService.updateProgress(jobId, count);
    }
}
