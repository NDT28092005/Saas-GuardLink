package com.affiliate.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClickEventDto implements Serializable {
    private String trackingSlug;
    private String ipAddress;
    private String userAgent;
    private String refererUrl;
    private boolean isUnique;
    private LocalDateTime timestamp;
}
