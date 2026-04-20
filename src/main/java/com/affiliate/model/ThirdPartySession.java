package com.affiliate.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "third_party_sessions", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "platform"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ThirdPartySession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String platform; // e.g., 'SHOPEE'

    @Column(name = "encrypted_cookies", columnDefinition = "TEXT", nullable = false)
    private String encryptedCookies;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private SessionStatus status = SessionStatus.VALID;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public enum SessionStatus {
        VALID,
        EXPIRED,
        CAPTCHA_REQUIRED,
        ERROR
    }
}
