package com.affiliate.controller;

import com.affiliate.dto.ApiResponse;
import com.affiliate.security.UserDetailsImpl;
import com.affiliate.service.OnboardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/onboarding")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class OnboardingController {

    private final OnboardingService onboardingService;

    private Long getCurrentUserId() {
        UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getId();
    }

    @PutMapping("/complete")
    public ResponseEntity<?> completeOnboarding() {
        onboardingService.completeOnboarding(getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Đã đánh dấu hoàn thành onboarding", null));
    }

    @PostMapping("/clean-slate")
    public ResponseEntity<?> cleanSlate() {
        onboardingService.clearDemoData(getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Đã quét sạch dữ liệu demo. Sẵn sàng cho chiến dịch thật!", null));
    }
}
