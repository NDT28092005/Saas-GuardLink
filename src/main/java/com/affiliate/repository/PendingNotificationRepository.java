package com.affiliate.repository;

import com.affiliate.model.PendingNotification;
import com.affiliate.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PendingNotificationRepository extends JpaRepository<PendingNotification, Long> {
    List<PendingNotification> findByUserAndProcessedFalse(User user);
}
