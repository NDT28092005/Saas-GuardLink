package com.affiliate.util;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Dịch vụ một-lần để sửa chữa Schema Database khi Hibernate ddl-auto không tự cập nhật được Check Constraints.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SchemaFixService {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void fixSchema() {
        try {
            log.info("[SchemaFix] Đang kiểm tra và sửa đổi ràng buộc platform trong bảng campaigns...");
            
            // Xóa ràng buộc cũ nếu tồn tại
            jdbcTemplate.execute("ALTER TABLE campaigns DROP CONSTRAINT IF EXISTS campaigns_platform_check");
            
            log.info("[SchemaFix] Đã xóa thành công ràng buộc campaigns_platform_check.");
        } catch (Exception e) {
            log.error("[SchemaFix] Lỗi khi sửa schema: {}", e.getMessage());
        }
    }
}
