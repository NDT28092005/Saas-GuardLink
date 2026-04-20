package com.affiliate.controller;

import com.affiliate.dto.AiChatRequest;
import com.affiliate.dto.ApiResponse;
import com.affiliate.service.AiAdvisorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AiAdvisorController {

    private final AiAdvisorService aiAdvisorService;

    @PostMapping("/chat")
    public ResponseEntity<ApiResponse<Map<String, String>>> chatWithAi(
            @Valid @RequestBody AiChatRequest request) {
        
        String reply = aiAdvisorService.analyzeWithClaude(request);
        
        return ResponseEntity.ok(ApiResponse.ok("Thành công", Map.of("reply", reply)));
    }
}
