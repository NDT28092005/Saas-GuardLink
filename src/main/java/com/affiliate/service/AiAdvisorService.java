package com.affiliate.service;

import com.affiliate.dto.AiChatRequest;
import com.affiliate.model.Campaign;
import com.affiliate.model.User;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.security.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiAdvisorService {

    private final CampaignRepository campaignRepository;
    private final UserRepository userRepository;

    @Value("${anthropic.api.key:}")
    private String anthropicApiKey;

    private Long getCurrentUserId() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getId();
    }

    public String analyzeWithClaude(AiChatRequest request) {
        String userQuestion = request.getMessage();
        Long userId = getCurrentUserId();
        List<Campaign> userCampaigns = campaignRepository.findAllByUserId(userId);
        
        log.info("AI Request received: {}", userQuestion);

        // Logic Hybrid
        if (anthropicApiKey == null || anthropicApiKey.trim().isEmpty() || "YOUR_CLAUDE_API_KEY_HERE".equals(anthropicApiKey)) {
            return generateRuleBasedMockReply(userQuestion, userCampaigns);
        }

        return generateRuleBasedMockReply(userQuestion, userCampaigns);
    }

    private String generateRuleBasedMockReply(String question, List<Campaign> campaigns) {
        long deadLinks = campaigns.stream().filter(c -> c.getLinkStatus() == Campaign.LinkStatus.DEAD).count();
        double totalRevenue = campaigns.stream().mapToDouble(c -> c.getRevenue().doubleValue()).sum();
        
        // Rules
        Campaign topCampaign = campaigns.stream()
            .max((c1, c2) -> Integer.compare(c1.getPerformanceScore(), c2.getPerformanceScore()))
            .orElse(null);
            
        Campaign worstCvrCampaign = campaigns.stream()
            .min((c1, c2) -> Double.compare(c1.getCvr(), c2.getCvr()))
            .orElse(null);

        // High click, Low Conversion Rule
        Campaign highClickLowCvr = campaigns.stream()
            .filter(c -> c.getClicks() > 100 && c.getCvr() < 2.0)
            .findFirst()
            .orElse(null);

        // Potential Rule (ít click nhưng hễ click là convert > 8%)
        Campaign potentialCampaign = campaigns.stream()
            .filter(c -> c.getClicks() > 10 && c.getClicks() <= 200 && c.getCvr() > 8.0)
            .findFirst()
            .orElse(null);

        String q = question.toLowerCase();
        
        if (q.contains("cvr thấp nhất") || q.contains("hiệu suất kém")) {
            if (worstCvrCampaign != null) {
                return "Dựa trên dữ liệu, chiến dịch có tỷ lệ chuyển đổi (CVR) thấp nhất hiện tại là **" + worstCvrCampaign.getName() + "** với CVR chỉ " + String.format("%.2f", worstCvrCampaign.getCvr()) + "%. "
                     + "Bạn nên kiểm tra lại tốc độ tải trang, giao diện Landing Page của đối tác hoặc điều chỉnh lại tệp khách hàng nhắm đến (Target Audience) cho danh mục " + worstCvrCampaign.getCategory() + ".";
            }
            return "Không tìm thấy chiến dịch nào có dữ liệu CVR thấp bất thường.";
        }
        
        if (q.contains("tối ưu doanh thu") || q.contains("tăng doanh thu")) {
            String advice = "Cách để tăng doanh thu nhanh nhất tuần này:\n";
            if (highClickLowCvr != null) {
                advice += "1. Hệ thống phát hiện **" + highClickLowCvr.getName() + "** đang cắn click rất mạnh (" + highClickLowCvr.getClicks() + " clicks) nhưng CVR quá thấp (" + String.format("%.2f", highClickLowCvr.getCvr()) + "%). Hãy rà soát ngay CTA (Call To Action) trên bài viết của bạn.\n";
            }
            if (potentialCampaign != null) {
                advice += "2. Trọng tâm: Chiến dịch **" + potentialCampaign.getName() + "** tiềm năng siêu cao (CVR " + String.format("%.2f", potentialCampaign.getCvr()) + "%). Hãy bơm thêm ngân sách Ads hoặc viết Email đẩy traffic trực tiếp vào chiến dịch này.\n";
            }
            if (highClickLowCvr == null && potentialCampaign == null) {
                advice += "Tập trung dồn ngân sách vào **" + (topCampaign != null ? topCampaign.getName() : "chiến dịch top đầu") + "** vì nó đang mang lại chỉ số Performance Score rất cao.";
            }
            return advice;
        }
        
        if (q.contains("hiệu quả nhất") || q.contains("top chiến dịch")) {
            if (topCampaign != null) {
                return "Chiến dịch vô địch của bạn hiện tại là **" + topCampaign.getName() + "**. \n"
                     + "Nó mang lại High Performance nhờ tạo ra **$" + topCampaign.getRevenue() + "** doanh thu qua " + topCampaign.getConversions() + " lượt chuyển đổi. \n"
                     + "Hãy giữ phong độ duy trì traffic cho chiến dịch này nhé!";
            }
            return "Chưa có chiến dịch nào đủ dữ liệu để xếp loại hiệu quả nhất.";
        }
        
        if (q.contains("link bị dead") || q.contains("link hỏng")) {
            if (deadLinks > 0) {
                return "Cảnh báo đỏ! Hệ thống phát hiện **" + deadLinks + "** Link đang trong trạng thái DEAD (không thể truy cập). \n\n"
                     + "Các link Affiliate bị hỏng này đang làm bạn lãng phí toàn bộ Traffic ném vào đó (Click nhưng không ra tiền). Ưu tiên xử lý: Hãy đăng nhập qua các nền tảng Partner lấy lại URL mới và cập nhật ngay vào bảng chiến dịch.";
            } else {
                return "Tuyệt vời, tất cả Affiliate Links của bạn đều đang sống (LIVE) hoặc chưa bị phát hiện chết. Bấm nút 'Quét Links' để xác minh lại nhé!";
            }
        }

        return "Mình là Affiliate AI Advisor. Mình đã phân tích " + campaigns.size() + " chiến dịch của bạn. Mình sử dụng các kịch bản phát hiện Potential và High-Click Low-Convert. Bạn cần lời khuyên ở ngách nào?";
    }
}
