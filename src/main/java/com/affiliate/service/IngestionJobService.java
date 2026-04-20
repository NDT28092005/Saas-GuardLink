package com.affiliate.service;

import com.affiliate.model.IngestionJob;
import com.affiliate.repository.IngestionJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class IngestionJobService {

    private final IngestionJobRepository jobRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateStatus(Long jobId, IngestionJob.JobStatus status, String error) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus(status);
            if (error != null) {
                job.setErrorDetails(error);
            }
            if (status == IngestionJob.JobStatus.COMPLETED || status == IngestionJob.JobStatus.FAILED) {
                job.setCompletedAt(LocalDateTime.now());
            }
            jobRepository.save(job);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateProgress(Long jobId, int total) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setTotalRecords(total);
            job.setSuccessCount(total);
            jobRepository.save(job);
        });
    }
}
