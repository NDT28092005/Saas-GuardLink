package com.affiliate.controller;

import com.affiliate.dto.ApiResponse;
import com.affiliate.dto.CampaignDto;
import com.affiliate.model.Campaign;
import com.affiliate.dto.ClickEventDto;
import com.affiliate.model.Campaign;
import com.affiliate.service.CampaignService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.affiliate.config.RabbitMQConfig;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@CrossOrigin(origins = "*") 
public class CampaignController {

    private final CampaignService campaignService;
    private final RabbitTemplate rabbitTemplate;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<CampaignDto.DashboardSummary>> getDashboardSummary() {
        Long userId = campaignService.getCurrentUserId();
        CampaignDto.DashboardSummary summary = campaignService.getDashboardSummary(userId);
        return ResponseEntity.ok(ApiResponse.ok("Lấy dữ liệu dashboard thành công", summary));
    }

    @GetMapping("/campaigns")
    public ResponseEntity<ApiResponse<List<CampaignDto.Response>>> getAllCampaigns() {
        List<CampaignDto.Response> responses = campaignService.getAllCampaigns().stream()
                .map(CampaignDto.Response::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok("Lấy danh sách thành công", responses));
    }

    @GetMapping("/campaigns/analytics")
    public ResponseEntity<ApiResponse<com.affiliate.dto.AnalyticsDto>> getAnalytics() {
        Long userId = campaignService.getCurrentUserId();
        com.affiliate.dto.AnalyticsDto analytics = campaignService.getAnalyticsSummary(userId);
        return ResponseEntity.ok(ApiResponse.ok("Lấy dữ liệu phân tích thành công", analytics));
    }

    @GetMapping("/campaigns/{id}")
    public ResponseEntity<ApiResponse<CampaignDto.Response>> getCampaignById(@PathVariable Long id) {
        Campaign campaign = campaignService.getCampaignById(id);
        return ResponseEntity.ok(ApiResponse.ok("Chi tiết campaign", CampaignDto.Response.from(campaign)));
    }

    @PostMapping("/campaigns")
    public ResponseEntity<ApiResponse<CampaignDto.Response>> createCampaign(
            @Valid @RequestBody CampaignDto.Request request) {
        
        Campaign saved = campaignService.createCampaign(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo thành công", CampaignDto.Response.from(saved)));
    }

    @PutMapping("/campaigns/{id}")
    public ResponseEntity<ApiResponse<CampaignDto.Response>> updateCampaign(
            @PathVariable Long id,
            @Valid @RequestBody CampaignDto.Request request) {
        
        Campaign updated = campaignService.updateCampaign(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật thành công", CampaignDto.Response.from(updated)));
    }

    @DeleteMapping("/campaigns/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCampaign(@PathVariable Long id) {
        campaignService.deleteCampaign(id);
        return ResponseEntity.ok(ApiResponse.ok("Xóa thành công", null));
    }

    @PostMapping("/campaigns/check-all-links")
    public ResponseEntity<ApiResponse<Void>> checkAllLinks() {
        campaignService.checkAllLinksForUser();
        return ResponseEntity.ok(ApiResponse.ok("Đã đẩy yêu cầu check link vào hàng đợi", null));
    }

    @DeleteMapping("/campaigns/demo")
    public ResponseEntity<ApiResponse<Void>> deleteDemoData() {
        campaignService.deleteDemoData();
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa toàn bộ dữ liệu demo", null));
    }

    @PostMapping("/campaigns/{id}/click")
    public ResponseEntity<ApiResponse<Void>> trackClick(@PathVariable Long id, HttpServletRequest request) {
        Campaign campaign = campaignService.getCampaignById(id);
        
        ClickEventDto dto = ClickEventDto.builder()
            .trackingSlug(campaign.getTrackingSlug())
            .ipAddress(request.getRemoteAddr())
            .userAgent(request.getHeader("User-Agent"))
            .refererUrl(request.getHeader("Referer"))
            .isUnique(true) // Giả định qua API là unique hoặc bỏ qua fraud check ở đây
            .timestamp(java.time.LocalDateTime.now())
            .build();
            
        rabbitTemplate.convertAndSend(RabbitMQConfig.CLICK_EXCHANGE, RabbitMQConfig.CLICK_ROUTING_KEY, dto);
        return ResponseEntity.accepted().body(ApiResponse.ok("Click đã được ghi nhận vào RabbitMQ", null));
    }
}
