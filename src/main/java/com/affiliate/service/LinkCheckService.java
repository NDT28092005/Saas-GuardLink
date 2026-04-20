package com.affiliate.service;

import com.affiliate.model.Campaign;
import com.affiliate.model.Campaign.LinkStatus;
import com.affiliate.model.LinkCheckResult;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.LinkCheckResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LinkCheckService {

    private final CampaignRepository campaignRepository;
    private final LinkCheckResultRepository linkCheckResultRepository;
    private final TelegramAlertService telegramAlertService;

    @Value("${affiliate.link-check.timeout-ms:8000}")
    private int timeoutMs;

    @Value("${affiliate.link-check.connect-timeout-ms:5000}")
    private int connectTimeoutMs;

    // ----------------------------------------------------------------
    // Async: check một link cụ thể
    // ----------------------------------------------------------------

    @Async
    public void checkCampaignLink(Campaign campaign) {
        log.debug("Checking link for campaign [id={}]: {}", campaign.getId(), campaign.getUrl());

        // Đánh dấu đang check
        LinkStatus oldStatus = campaign.getLinkStatus();
        campaign.setLinkStatus(LinkStatus.CHECKING);
        campaignRepository.save(campaign);

        long start = System.currentTimeMillis();
        LinkStatus result;
        int httpCode = -1;
        String errorMsg = null;

        try {
            URL url = new URL(campaign.getUrl());
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(true);
            // Giả lập browser để tránh bị block 403
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (compatible; AffiliateBot/1.0)");

            httpCode = conn.getResponseCode();
            conn.disconnect();

            // 2xx và 3xx đều coi là LIVE
            result = (httpCode >= 200 && httpCode < 400) ? LinkStatus.LIVE : LinkStatus.DEAD;

            if (result == LinkStatus.DEAD) {
                errorMsg = "HTTP " + httpCode;
            }

        } catch (java.net.SocketTimeoutException e) {
            result = LinkStatus.DEAD;
            errorMsg = "Timeout sau " + timeoutMs + "ms";
            log.warn("Timeout checking [id={}]: {}", campaign.getId(), campaign.getUrl());
        } catch (java.net.UnknownHostException e) {
            result = LinkStatus.DEAD;
            errorMsg = "Domain không tồn tại: " + e.getMessage();
        } catch (Exception e) {
            result = LinkStatus.DEAD;
            errorMsg = e.getClass().getSimpleName() + ": " + e.getMessage();
            log.error("Error checking link [id={}]: {}", campaign.getId(), e.getMessage());
        }

        long elapsed = System.currentTimeMillis() - start;

        // Lưu kết quả vào lịch sử
        LinkCheckResult checkResult = LinkCheckResult.builder()
                .campaign(campaign)
                .status(result)
                .httpStatusCode(httpCode > 0 ? httpCode : null)
                .errorMessage(errorMsg)
                .responseTimeMs(elapsed)
                .build();
        linkCheckResultRepository.save(checkResult);

        // Cập nhật campaign
        campaign.setLinkStatus(result);
        campaign.setLastCheckedAt(LocalDateTime.now());
        campaign.setLastCheckError(errorMsg);
        campaignRepository.save(campaign);

        log.info("Link check [id={}] '{}' → {} ({}ms)",
                campaign.getId(), campaign.getName(), result, elapsed);
                
        // Auto Smart Routing & Telegram Alert
        if (result == LinkStatus.DEAD && oldStatus != LinkStatus.DEAD) {
            com.affiliate.model.User user = campaign.getUser();
            if (user != null && user.getTelegramChatId() != null && !user.getTelegramChatId().isEmpty()) {
                String safeName = telegramAlertService.escapeMarkdownV2(campaign.getName());
                String safeUrl = telegramAlertService.escapeMarkdownV2(campaign.getUrl());
                String safeError = telegramAlertService.escapeMarkdownV2(errorMsg != null ? errorMsg : "Unknown");
                
                String message = "🚨 *SỰ CỐ ĐỨT GÃY LINK*\n\n" +
                                 "Link của bạn vừa trả mã lỗi và không thể truy cập:\n" +
                                 "\\- *Chiến dịch:* " + safeName + "\n" +
                                 "\\- *URL:* " + safeUrl + "\n" +
                                 "\\- *Lỗi:* " + safeError + "\n\n" +
                                 "✅ *Smart Routing* của bạn \\(nếu có bật\\) đã tự động chuyển hướng traffic sang Link Dự Phòng\\.";
                                 
                telegramAlertService.sendMessageAsync(user.getTelegramChatId(), message);
            }
        }
    }

    // ----------------------------------------------------------------
    // Scheduled: tự động check mỗi 15 phút
    // ----------------------------------------------------------------

    @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT1M")
    public void scheduledLinkCheck() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(15);
        List<Campaign> stale = campaignRepository.findCampaignsNeedingLinkCheck(threshold);

        if (stale.isEmpty()) {
            log.debug("Scheduled link check: no campaigns need checking");
            return;
        }

        log.info("Scheduled link check: {} campaigns to check", stale.size());
        stale.forEach(this::checkCampaignLink);
    }

    // ----------------------------------------------------------------
    // Lịch sử check của một campaign
    // ----------------------------------------------------------------

    public List<LinkCheckResult> getHistory(Long campaignId) {
        return linkCheckResultRepository.findByCampaignIdOrderByCheckedAtDesc(campaignId);
    }
}
