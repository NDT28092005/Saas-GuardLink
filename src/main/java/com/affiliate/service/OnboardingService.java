package com.affiliate.service;

import com.affiliate.event.UserRegisteredEvent;
import com.affiliate.model.*;
import com.affiliate.repository.ActionableInsightRepository;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OnboardingService {

    private final CampaignRepository campaignRepository;
    private final ActionableInsightRepository insightRepository;
    private final UserRepository userRepository;

    @Async
    @EventListener // Use @EventListener instead of TransactionalEventListener to ensure it fires even without a wrapping transaction
    public void handleUserRegistered(UserRegisteredEvent event) {
        log.info("[Onboarding] Nhận sự kiện đăng ký cho user ID: {}. Đang khởi tạo dữ liệu demo...", event.getUser().getId());
        try {
            seedDemoData(event.getUser());
            log.info("[Onboarding] Thành công: Chèn dữ liệu demo cho user ID: {}", event.getUser().getId());
        } catch (Exception e) {
            log.error("[Onboarding] Thất bại: Lỗi nghiêm trọng khi tạo dữ liệu demo cho user ID: {}. Error: {}", event.getUser().getId(), e.getMessage(), e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void seedDemoData(User user) {
        // Idempotency Check
        // Reload user to ensure we have the freshest state
        User freshUser = userRepository.findById(user.getId()).orElseThrow();
        if (freshUser.isHasOnboarded()) {
            log.info("[Onboarding] Người dùng ID: {} đã hoàn tất onboarding. Bỏ qua seed data.", freshUser.getId());
            return;
        }

        log.info("[Onboarding] Đang tiến hành tạo dữ liệu demo cho user id: {} ...", freshUser.getId());
        
        // 1. Campaign A: Rising Star
        Campaign c1 = Campaign.builder()
                .user(freshUser)
                .name("[DEMO] Shopee Tech - Phụ kiện Apple")
                .url("https://shopee.vn/apple-accessories")
                .platform(Campaign.Platform.SHOPEE)
                .category("Electronics")
                .commissionRate(new BigDecimal("8.5"))
                .clicks(2450L)
                .conversions(180L)
                .revenue(new BigDecimal("1250.00"))
                .linkStatus(Campaign.LinkStatus.LIVE)
                .trackingSlug("demo-rising-star")
                .isDemo(true)
                .build();
        campaignRepository.save(c1);

        // 2. Campaign B: Dead Link
        Campaign c2 = Campaign.builder()
                .user(freshUser)
                .name("[DEMO] Lazada Home - Flash Sale")
                .url("https://lazada.vn/expired-sale")
                .platform(Campaign.Platform.LAZADA)
                .category("Home & Living")
                .commissionRate(new BigDecimal("5.0"))
                .clicks(1200L)
                .conversions(0L)
                .revenue(BigDecimal.ZERO)
                .linkStatus(Campaign.LinkStatus.DEAD)
                .lastCheckError("HTTP 404: Page Not Found")
                .trackingSlug("demo-dead-link")
                .isDemo(true)
                .build();
        campaignRepository.save(c2);

        // 3. Campaign C: Scaling Opportunity
        Campaign c3 = Campaign.builder()
                .user(freshUser)
                .name("[DEMO] Tiktok Shop - Mỹ phẩm GenZ")
                .url("https://tiktok.com/shop/beauty")
                .platform(Campaign.Platform.TIKTOK)
                .category("Beauty")
                .commissionRate(new BigDecimal("12.0"))
                .clicks(5200L)
                .conversions(45L)
                .revenue(new BigDecimal("800.00"))
                .linkStatus(Campaign.LinkStatus.LIVE)
                .trackingSlug("demo-scaling")
                .isDemo(true)
                .build();
        campaignRepository.save(c3);

        // --- Tạo Insights ---

        // Insight 1: Critical Dead Link
        insightRepository.save(ActionableInsight.builder()
                .user(freshUser)
                .campaign(c2)
                .type(InsightType.URGENT)
                .ruleName("DeadLinkRule")
                .title("Cảnh báo khẩn cấp: Link Affiliate Đã Chết")
                .message("Chiến dịch [DEMO] Lazada đang trỏ về trang 404. Hệ thống ước tính bạn đã lãng phí hơn $50 hoa hồng trong 24h qua. Hãy nhấn 'Sửa Link' ngay!")
                .impactScore(95)
                .status(InsightStatus.UNREAD)
                .isDemo(true)
                .build());

        // Insight 2: Rising Star
        insightRepository.save(ActionableInsight.builder()
                .user(freshUser)
                .campaign(c1)
                .type(InsightType.OPPORTUNITY)
                .ruleName("RisingStarRule")
                .title("Rising Star: Cơ hội bùng nổ doanh thu")
                .message("Chiến dịch [DEMO] Shopee Apple đang có CVR tăng vọt 150% so với trung bình. Đề xuất: Tăng traffic từ quảng cáo Facebook để tối ưu lợi nhuận.")
                .impactScore(85)
                .status(InsightStatus.UNREAD)
                .isDemo(true)
                .build());

        // Insight 3: Low CVR
        insightRepository.save(ActionableInsight.builder()
                .user(freshUser)
                .campaign(c3)
                .type(InsightType.OPTIMIZATION)
                .ruleName("HighTrafficLowCvrRule")
                .title("Tối ưu traffic: Tỷ lệ chuyển đổi thấp")
                .message("Chiến dịch [DEMO] Mỹ phẩm nhận được hơn 5000 click nhưng CVR chỉ đạt 0.8%. Thử kiểm tra lại nội dung bài viết hoặc đổi sang sản phẩm Best-seller cùng ngách.")
                .impactScore(70)
                .status(InsightStatus.UNREAD)
                .isDemo(true)
                .build());

        // Insight 4: Peak Period Tip
        insightRepository.save(ActionableInsight.builder()
                .user(freshUser)
                .type(InsightType.ADVISORY)
                .ruleName("PeakPeriodRule")
                .title("Mẹo chuẩn bị cho Siêu Sale 11.11")
                .message("Ngành hàng Điện tử dự kiến sẽ tăng trưởng 300% trong dịp 11.11 tới. Bạn nên bắt đầu xây dựng nội dung cho các sản phẩm Apple ngay từ bây giờ.")
                .impactScore(50)
                .status(InsightStatus.UNREAD)
                .isDemo(true)
                .build());

        log.info("[Onboarding] Hoàn tất tạo dữ liệu demo cho user: {}", user.getEmail());
    }

    @Transactional
    public void completeOnboarding(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        user.setHasOnboarded(true);
        userRepository.save(user);
    }

    @Transactional
    public void clearDemoData(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        insightRepository.deleteByUserIdAndIsDemoTrue(userId);
        campaignRepository.deleteByUserIdAndIsDemoTrue(userId);
        log.info("[Onboarding] Đã dọn dẹp dữ liệu demo cho user: {}", user.getEmail());
    }
}
