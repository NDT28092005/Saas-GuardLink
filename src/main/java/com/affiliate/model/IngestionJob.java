package com.affiliate.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ingestion_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IngestionJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DataSource dataSource;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private JobStatus status = JobStatus.PENDING;

    /** Tên file CSV hoặc API endpoint đã gọi */
    @Column(name = "source_info", length = 500)
    private String sourceInfo;

    /** Tổng số dòng/records xử lý */
    @Column(name = "total_records")
    @Builder.Default
    private int totalRecords = 0;

    /** Số dòng import thành công */
    @Column(name = "success_count")
    @Builder.Default
    private int successCount = 0;

    /** Số dòng lỗi */
    @Column(name = "error_count")
    @Builder.Default
    private int errorCount = 0;

    /** Chi tiết lỗi (JSON array hoặc text) */
    @Column(name = "error_details", length = 5000)
    private String errorDetails;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public enum DataSource {
        CSV_UPLOAD,
        ACCESSTRADE_API,
        SHOPEE_API,
        SHOPEE_SCRAPER
    }

    public enum JobStatus {
        PENDING,
        RUNNING,
        COMPLETED,
        FAILED
    }
}
