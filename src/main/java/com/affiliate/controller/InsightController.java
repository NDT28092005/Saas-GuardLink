package com.affiliate.controller;

import com.affiliate.dto.ApiResponse;
import com.affiliate.dto.InsightDto;
import com.affiliate.engine.RecommendationEngineService;
import com.affiliate.model.ActionableInsight;
import com.affiliate.model.User;
import com.affiliate.repository.ActionableInsightRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.security.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/insights")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class InsightController {

    private final ActionableInsightRepository insightRepository;
    private final RecommendationEngineService recommendationEngineService;
    private final UserRepository userRepository;

    private Long getCurrentUserId() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getId();
    }

    @GetMapping
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<?> getActiveInsights() {
        // Chỉ lấy các gợi ý chưa xử lý (UNREAD)
        List<ActionableInsight> insights = insightRepository.findActiveInsights(
                getCurrentUserId(), com.affiliate.model.InsightStatus.UNREAD);
        List<InsightDto> dtos = insights.stream().map(InsightDto::from).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok("Thành công", dtos));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateInsightStatus(@PathVariable Long id, @RequestParam String status) {
        com.affiliate.model.InsightStatus newStatus = com.affiliate.model.InsightStatus.valueOf(status.toUpperCase());
        
        ActionableInsight insight = insightRepository.findById(id)
                .filter(i -> i.getUser().getId().equals(getCurrentUserId()))
                .orElseThrow(() -> new RuntimeException("Insight not found"));
        
        insight.setStatus(newStatus);
        if (newStatus == com.affiliate.model.InsightStatus.RESOLVED) {
            insight.setResolvedAt(LocalDateTime.now());
        }
        insightRepository.save(insight);
        
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật trạng thái insight thành " + status, null));
    }

    @PostMapping("/trigger-engine")
    public ResponseEntity<?> triggerEngineNow() {
        // Force quét toàn bộ users để user test thử dễ dàng
        List<User> users = userRepository.findAll();
        for (User user : users) {
             recommendationEngineService.processUser(user);
        }
        return ResponseEntity.ok(ApiResponse.ok("Đã cưỡng ép chạy phân tích cho TOÀN BỘ User!", null));
    }
}
