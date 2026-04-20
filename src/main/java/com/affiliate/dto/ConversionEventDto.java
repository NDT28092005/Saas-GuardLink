package com.affiliate.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversionEventDto implements Serializable {

    /** Slug của campaign (dùng Short-Link làm khoá tra cứu) */
    private String trackingSlug;

    /** Mã đơn hàng do Merchant cung cấp */
    private String orderId;

    /** Tổng giá trị đơn hàng */
    private BigDecimal orderAmount;

    /** Hoa hồng (nếu Merchant truyền thẳng; nếu null thì hệ thống tự tính từ commissionRate) */
    private BigDecimal commissionAmount;

    /** IP khách hàng */
    private String customerIp;

    private LocalDateTime timestamp;
}
