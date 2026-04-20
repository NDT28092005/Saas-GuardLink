package com.affiliate.repository;

import com.affiliate.model.ThirdPartySession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ThirdPartySessionRepository extends JpaRepository<ThirdPartySession, Long> {
    Optional<ThirdPartySession> findByUserIdAndPlatform(Long userId, String platform);
}
