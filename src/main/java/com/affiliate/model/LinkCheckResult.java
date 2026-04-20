package com.affiliate.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "link_check_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Campaign.LinkStatus status;

    private Integer httpStatusCode;

    @Column(length = 512)
    private String errorMessage;

    private Long responseTimeMs;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime checkedAt;
}
