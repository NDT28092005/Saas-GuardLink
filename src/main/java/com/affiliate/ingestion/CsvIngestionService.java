package com.affiliate.ingestion;

import com.affiliate.model.Campaign;
import com.affiliate.model.IngestionJob;
import com.affiliate.model.User;
import com.affiliate.repository.CampaignRepository;
import com.affiliate.repository.IngestionJobRepository;
import com.affiliate.util.SlugUtil;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

/**
 * CSV Ingestion Service — Import hàng loạt chiến dịch từ file CSV.
 *
 * Định dạng CSV yêu cầu (header dòng 1):
 *   name,url,platform,category,commission_rate,clicks,conversions,revenue
 *
 * Ví dụ:
 *   Campaign ABC,https://example.com/offer,SHOPEE_API,Tech,8.5,0,0,0
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CsvIngestionService {

    private final CampaignRepository campaignRepository;
    private final IngestionJobRepository jobRepository;

    @Transactional
    public IngestionJob importCsv(MultipartFile file, User user) {
        IngestionJob job = IngestionJob.builder()
                .user(user)
                .dataSource(IngestionJob.DataSource.CSV_UPLOAD)
                .sourceInfo(file.getOriginalFilename())
                .status(IngestionJob.JobStatus.RUNNING)
                .startedAt(LocalDateTime.now())
                .build();
        job = jobRepository.save(job);

        List<String> errors = new ArrayList<>();
        int successCount = 0;
        int totalRecords = 0;

        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            List<String[]> allRows = reader.readAll();

            if (allRows.isEmpty()) {
                job.setStatus(IngestionJob.JobStatus.FAILED);
                job.setErrorDetails("File CSV trống");
                job.setCompletedAt(LocalDateTime.now());
                return jobRepository.save(job);
            }

            // Dòng 1 là header
            String[] headers = allRows.get(0);
            Map<String, Integer> headerMap = new HashMap<>();
            for (int i = 0; i < headers.length; i++) {
                headerMap.put(headers[i].trim().toLowerCase().replace(" ", "_"), i);
            }

            // Validate required headers
            List<String> requiredHeaders = List.of("name", "url", "platform", "category");
            for (String rh : requiredHeaders) {
                if (!headerMap.containsKey(rh)) {
                    job.setStatus(IngestionJob.JobStatus.FAILED);
                    job.setErrorDetails("Thiếu cột bắt buộc: " + rh + ". Các cột cần có: name,url,platform,category,commission_rate");
                    job.setCompletedAt(LocalDateTime.now());
                    return jobRepository.save(job);
                }
            }

            // Duyệt từ dòng 2
            for (int rowIdx = 1; rowIdx < allRows.size(); rowIdx++) {
                totalRecords++;
                String[] row = allRows.get(rowIdx);
                try {
                    Campaign campaign = parseCampaignFromRow(row, headerMap, user);
                    campaignRepository.save(campaign);
                    successCount++;
                } catch (Exception e) {
                    String errMsg = "Dòng " + (rowIdx + 1) + ": " + e.getMessage();
                    errors.add(errMsg);
                    log.warn("[CSV IMPORT] {}", errMsg);
                }
            }

        } catch (Exception e) {
            job.setStatus(IngestionJob.JobStatus.FAILED);
            job.setErrorDetails("Lỗi đọc file CSV: " + e.getMessage());
            job.setCompletedAt(LocalDateTime.now());
            return jobRepository.save(job);
        }

        job.setTotalRecords(totalRecords);
        job.setSuccessCount(successCount);
        job.setErrorCount(errors.size());
        job.setErrorDetails(errors.isEmpty() ? null : String.join("\n", errors.subList(0, Math.min(errors.size(), 50))));
        job.setStatus(errors.size() == totalRecords ? IngestionJob.JobStatus.FAILED : IngestionJob.JobStatus.COMPLETED);
        job.setCompletedAt(LocalDateTime.now());
        return jobRepository.save(job);
    }

    private Campaign parseCampaignFromRow(String[] row, Map<String, Integer> headerMap, User user) {
        String name = getCell(row, headerMap, "name");
        String url = getCell(row, headerMap, "url");
        String platformStr = getCell(row, headerMap, "platform").toUpperCase();
        String category = getCell(row, headerMap, "category");

        if (name.isEmpty() || url.isEmpty()) {
            throw new IllegalArgumentException("name và url không được rỗng");
        }

        Campaign.Platform platform;
        try {
            platform = Campaign.Platform.valueOf(platformStr);
        } catch (IllegalArgumentException e) {
            platform = Campaign.Platform.OTHER;
        }

        BigDecimal commissionRate = parseDecimal(getCell(row, headerMap, "commission_rate"), BigDecimal.ZERO);
        Long clicks = parseLong(getCell(row, headerMap, "clicks"), 0L);
        Long conversions = parseLong(getCell(row, headerMap, "conversions"), 0L);
        BigDecimal revenue = parseDecimal(getCell(row, headerMap, "revenue"), BigDecimal.ZERO);

        return Campaign.builder()
                .user(user)
                .name(name)
                .url(url)
                .platform(platform)
                .category(category)
                .commissionRate(commissionRate)
                .clicks(clicks)
                .conversions(conversions)
                .revenue(revenue)
                .linkStatus(Campaign.LinkStatus.UNCHECKED)
                .trackingSlug(SlugUtil.generate(8))
                .postbackSecretKey(UUID.randomUUID().toString().replace("-", ""))
                .build();
    }

    private String getCell(String[] row, Map<String, Integer> headerMap, String columnName) {
        Integer idx = headerMap.get(columnName);
        if (idx == null || idx >= row.length) return "";
        return row[idx].trim();
    }

    private BigDecimal parseDecimal(String val, BigDecimal defaultVal) {
        if (val == null || val.isEmpty()) return defaultVal;
        try { return new BigDecimal(val); } catch (NumberFormatException e) { return defaultVal; }
    }

    private Long parseLong(String val, Long defaultVal) {
        if (val == null || val.isEmpty()) return defaultVal;
        try { return Long.parseLong(val); } catch (NumberFormatException e) { return defaultVal; }
    }
}
