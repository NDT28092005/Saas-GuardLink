package com.affiliate.controller;

import com.affiliate.dto.ApiResponse;
import com.affiliate.ingestion.AccessTradeIngestionService;
import com.affiliate.ingestion.CsvIngestionService;
import com.affiliate.ingestion.ShopeeIngestionService;
import com.affiliate.model.IngestionJob;
import com.affiliate.model.User;
import com.affiliate.repository.IngestionJobRepository;
import com.affiliate.repository.UserRepository;
import com.affiliate.security.UserDetailsImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ingestion")
@RequiredArgsConstructor
@Slf4j
public class DataIngestionController {

    private final CsvIngestionService csvIngestionService;
    private final AccessTradeIngestionService accessTradeService;
    private final ShopeeIngestionService shopeeService;
    private final IngestionJobRepository jobRepository;
    private final UserRepository userRepository;

    // ==================== CSV Upload ====================

    /**
     * Upload CSV file để import hàng loạt campaigns.
     * POST /api/v1/ingestion/csv  (multipart/form-data, field name = "file")
     */
    @PostMapping("/csv")
    public ResponseEntity<?> uploadCsv(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("File trống"));
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Chỉ chấp nhận file .csv"));
        }

        User user = getCurrentUser();
        IngestionJob job = csvIngestionService.importCsv(file, user);

        return ResponseEntity.ok(ApiResponse.ok("Import CSV hoàn tất", Map.of(
                "jobId", job.getId(),
                "status", job.getStatus(),
                "totalRecords", job.getTotalRecords(),
                "successCount", job.getSuccessCount(),
                "errorCount", job.getErrorCount(),
                "errorDetails", job.getErrorDetails() != null ? job.getErrorDetails() : ""
        )));
    }

    // ==================== AccessTrade Sync ====================

    /**
     * Trigger đồng bộ thủ công từ AccessTrade API.
     * POST /api/v1/ingestion/accesstrade/sync
     */
    @PostMapping("/accesstrade/sync")
    public ResponseEntity<?> syncAccessTrade() {
        User user = getCurrentUser();
        IngestionJob job = accessTradeService.syncConversions(user);
        return ResponseEntity.ok(ApiResponse.ok("Đồng bộ AccessTrade " + job.getStatus(), toJobSummary(job)));
    }

    // ==================== Shopee Sync ====================

    /**
     * Trigger đồng bộ thủ công từ Shopee API.
     * POST /api/v1/ingestion/shopee/sync
     */
    @PostMapping("/shopee/sync")
    public ResponseEntity<?> syncShopee() {
        User user = getCurrentUser();
        IngestionJob job = shopeeService.syncOrders(user);
        return ResponseEntity.ok(ApiResponse.ok("Đồng bộ Shopee " + job.getStatus(), toJobSummary(job)));
    }

    // ==================== Job History ====================

    /**
     * Lấy lịch sử các lần import/sync.
     * GET /api/v1/ingestion/jobs
     */
    @GetMapping("/jobs")
    public ResponseEntity<?> getJobHistory() {
        Long userId = getCurrentUserId();
        List<IngestionJob> jobs = jobRepository.findByUserIdOrderByCreatedAtDesc(userId);
        
        List<Map<String, Object>> summaries = jobs.stream()
                .map(this::toJobSummary)
                .toList();

        return ResponseEntity.ok(ApiResponse.ok("Lịch sử import", summaries));
    }

    // ==================== Helpers ====================

    private Map<String, Object> toJobSummary(IngestionJob job) {
        return Map.of(
                "id", job.getId(),
                "dataSource", job.getDataSource(),
                "status", job.getStatus(),
                "sourceInfo", job.getSourceInfo() != null ? job.getSourceInfo() : "",
                "totalRecords", job.getTotalRecords(),
                "successCount", job.getSuccessCount(),
                "errorCount", job.getErrorCount(),
                "startedAt", job.getStartedAt() != null ? job.getStartedAt().toString() : "",
                "completedAt", job.getCompletedAt() != null ? job.getCompletedAt().toString() : ""
        );
    }

    private User getCurrentUser() {
        UserDetailsImpl ud = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userRepository.findById(ud.getId()).orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Long getCurrentUserId() {
        UserDetailsImpl ud = (UserDetailsImpl) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ud.getId();
    }
}
