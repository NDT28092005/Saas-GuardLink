package com.affiliate.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DatabaseCleanup {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void cleanup() {
        log.info("[DatabaseCleanup] Đang quét và dọn dẹp Database chuyên sâu...");
        String[] constraintsToDrop = {
            "is_resolved", 
            "actionable_insights_is_resolved_check", 
            "actionable_insights_resolved_check"
        };
        
        for (String constraint : constraintsToDrop) {
            try {
                jdbcTemplate.execute("ALTER TABLE actionable_insights DROP CONSTRAINT IF EXISTS \"" + constraint + "\"");
                log.info("[DatabaseCleanup] Đã thử xóa constraint: {}", constraint);
            } catch (Exception e) {
                log.warn("[DatabaseCleanup] Không thể xóa constraint {} (có thể không tồn tại): {}", constraint, e.getMessage());
            }
        }

        try {
            // Xóa các cột cũ nếu vẫn còn tồn tại để tránh xung đột logic NOT NULL
            jdbcTemplate.execute("ALTER TABLE actionable_insights DROP COLUMN IF EXISTS resolved");
            jdbcTemplate.execute("ALTER TABLE actionable_insights DROP COLUMN IF EXISTS is_resolved");
            
            // THÊM CÁC CỘT MỚI (Nếu chưa có)
            jdbcTemplate.execute("ALTER TABLE campaigns ADD COLUMN IF NOT EXISTS is_demo BOOLEAN DEFAULT FALSE");
            jdbcTemplate.execute("ALTER TABLE actionable_insights ADD COLUMN IF NOT EXISTS is_demo BOOLEAN DEFAULT FALSE");
            jdbcTemplate.execute("ALTER TABLE users ADD COLUMN IF NOT EXISTS has_onboarded BOOLEAN DEFAULT FALSE");

            // SỬA DỮ LIỆU CŨ (Nếu có dữ liệu không hợp lệ với Enum mới)
            jdbcTemplate.execute("UPDATE campaigns SET platform = 'OTHER' WHERE platform NOT IN ('SHOPEE', 'TIKTOK', 'LAZADA', 'ACCESSTRADE', 'OTHER')");
            
            log.info("[DatabaseCleanup] Đã dọn dẹp các cột cũ, đảm bảo các cột Onboarding tồn tại và đồng bộ dữ liệu Platform.");
        } catch (Exception e) {
            log.warn("[DatabaseCleanup] Lỗi khi cập nhật schema: {}", e.getMessage());
        }
    }
}
