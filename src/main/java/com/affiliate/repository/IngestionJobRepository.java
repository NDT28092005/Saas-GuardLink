package com.affiliate.repository;

import com.affiliate.model.IngestionJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IngestionJobRepository extends JpaRepository<IngestionJob, Long> {
    List<IngestionJob> findByUserIdOrderByCreatedAtDesc(Long userId);
}
