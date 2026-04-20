# 🏆 Tài liệu Toàn cảnh Kiến trúc Hệ thống AffiliSaaS

Tài liệu này cung cấp cái nhìn tổng thể về cấu trúc mã nguồn, luồng dữ liệu và thiết lập hạ tầng của dự án Affiliate System. Dành riêng cho nhân sự IT mới tiếp nhận.

---

## 1. Sơ đồ Kiến trúc Tổng thể (High-Level Architecture)

Hệ thống được thiết kế theo kiến trúc **Event-Driven & Caching-First** để đảm bảo khả năng chịu tải cao (High Concurrency).

```mermaid
graph TD
    User((Affiliate User)) -->|Browser| FE[Frontend: index.html - app.js]
    FE -->|API Requests| SEC[SecurityConfig - JWT Filter]
    Merchant((Merchant Platform)) -->|Server-to-Server| PB_CTRL
    
    subgraph Spring_Boot_Backend
        SEC --> CTRL[Controllers]
        CTRL --> SVC[Services]
        
        subgraph Logic_Engine
            SVC --> REC[RecommendationEngineService - Cron 30m]
            REC --> RULES[Rules: HighPotential, DeadLink, etc.]
        end
        
        subgraph Click_Pipeline
            TRK_CTRL[TrackingController GET /t/slug] -->|Fraud Check| REDIS_FRAUD[(Redis: Fraud IP Cache)]
            TRK_CTRL -->|Push ClickEventDto| CLK_Q[[RabbitMQ: click-queue]]
            CLK_Q --> CLK_LIS[ClickEventListener]
            CLK_LIS -->|INSERT click_events + INCREMENT clicks| DB
        end
        
        subgraph Conversion_Pipeline
            PB_CTRL[PostbackController GET /api/v1/postback] -->|Push ConversionEventDto| CONV_Q[[RabbitMQ: conversion-queue]]
            CONV_Q --> CONV_LIS[ConversionEventListener]
            CONV_LIS -->|INSERT conversion_events + INCREMENT conversions + ADD revenue| DB
        end
    end

    subgraph Data_Storage
        SVC -->|Cache Dashboard| REDIS_CACHE[(Redis: TTL 1h)]
        SVC -->|CRUD| DB[(PostgreSQL: affiliatedb)]
        RULES -->|Store Insights| DB
    end
```

---

## 2. Chi tiết Thành phần Công nghệ (Tech Stack)

| Thành phần | Công nghệ / Thư viện | Vai trò |
| :--- | :--- | :--- |
| **Core Framework** | Spring Boot 3.2.0 | Core Backend logic & Dependency Injection. |
| **Database** | PostgreSQL | Lưu trữ quan hệ: User, Campaign, Insights, Click Logs. |
| **Cache & Fraud** | Redis | Cache Dashboard dữ liệu nặng & Chặn IP Spam click. |
| **Message Queue** | RabbitMQ | Xử lý tăng Click bất đồng bộ, tránh nghẽn Web Server. |
| **Security** | Spring Security + JWT | Quản lý phiên đăng nhập và bảo mật API. |
| **Logic Engine** | Spring Scheduling | Chạy ngầm các Rule máy học rà soát hiệu suất. |

---

## 3. Cấu trúc Mã nguồn (Package Structure)

Dưới đây là các File quan trọng nhất bạn cần nắm giữ:

### 📂 `com.affiliate.model` (Thực thể Dữ liệu)
- **`User.java`**: Thông tin tài khoản.
- **`Campaign.java`**: Trung tâm dữ liệu chiến dịch (Clicks, CVR, Revenue, `trackingSlug`).
- **`ClickEvent.java`**: Log thô của từng cú click (IP, UserAgent, Referer).
- **`ConversionEvent.java`**: Log đơn hàng (orderId, orderAmount, commissionAmount, status).
- **`ActionableInsight.java`**: Các gợi ý được sinh ra từ Engine (URGENT, SCALING...).

### 📂 `com.affiliate.engine` (Lõi Phân tích)
- **`RecommendationRule.java`**: Interface định nghĩa các quy tắc rà soát.
- **`RecommendationEngineService.java`**: Chạy `@Scheduled` mỗi 30 phút để quét toàn bộ hệ thống.
- **`rules/*.java`**: Các Rule thực tế (DeadLinkRule, ZombieLinkRule, PlatformAnomalyRule...).

### 📂 `com.affiliate.controller` (Cổng giao tiếp)
- **`AuthController.java`**: Login/Register.
- **`CampaignController.java`**: Quản lý chiến dịch & Dashboard.
- **`TrackingController.java`**: **Công khai** - Tiếp nhận Click từ Short-Link `GET /t/{slug}`.
- **`PostbackController.java`**: **Công khai** - Nhận Conversion từ Merchant `GET /api/v1/postback`.
- **`InsightController.java`**: API cho Action Center (Gợi ý hành động).

### 📂 `com.affiliate.service` (Xử lý nghiệp vụ)
- **`ClickEventListener.java`**: `@RabbitListener(click-queue)` lưu Click vào Postgres.
- **`ConversionEventListener.java`**: `@RabbitListener(conversion-queue)` lưu Conversion + cập nhật Revenue.
- **`LinkCheckService.java`**: Kiểm tra trạng thái HTTP 200/404 của link affiliate.

---

## 4. Luồng Dữ liệu Mấu chốt (Critical Data Flows)

### A. Luồng Click Tracking (Zero-Lock Flow)
1. User click vào Short-Link `/t/M2k8z`.
2. `TrackingController` kiểm tra IP trong Redis (`fraud:slug:ip`).
3. Nếu IP mới -> Đánh dấu `isUnique = true`.
4. Ném Payload `ClickEventDto` vào RabbitMQ `click-queue`.
5. Redirect Khách sang Link đích ngay lập tức (< 10ms).
6. `ClickEventListener` nhận tin nhắn -> Lưu `ClickEvent` vào DB -> `UPDATE campaigns SET clicks = clicks + 1`.

### B. Luồng Conversion Tracking (Secure Postback S2S)

Merchant gọi API với URL format:
```
GET /api/v1/postback?slug=M2k8z&order_id=ORD-123&amount=99.99&commission=9.99&timestamp=1712678901&nonce=a1b2c3d4&signature=abc123
```

Signature Formula (Merchant phải tính phía họ):
```
payload   = "{slug}|{order_id}|{amount}|{timestamp}|{nonce}"
signature = HMAC-SHA256(campaign.postbackSecretKey, payload) → hex
```

**4 Lớp Bảo Mật (`PostbackSecurityService`):**

| Lớp | Kỹ thuật | Mục đích | Cơ chế |
|:---|:---|:---|:---|
| 1 | HMAC-SHA256 | Chống Fake Revenue | Secret key riêng mỗi Campaign, Merchant không biết key = không giả được chữ ký |
| 2 | Timestamp Window ±5m | Chống Replay Attack | Request quá 5 phút sẽ bị từ chối |
| 3 | Nonce (Redis TTL 10m) | Chống Replay Attack | Mỗi nonce chỉ dùng 1 lần duy nhất |
| 4 | Rate Limiter (Redis) | Chống Spam | Tối đa 60 postback/phút/IP |
| 5 | Order ID Dedup (DB) | Chống trùng đơn | Mỗi order_id chỉ ghi nhận 1 lần |

Sau khi qua đủ 5 lớp:
1. `PostbackController` ném `ConversionEventDto` vào RabbitMQ `conversion-queue`.
2. `ConversionEventListener` lưu `ConversionEvent` + cộng `conversions + 1` + cộng `revenue`.
3. Dashboard FE hiển thị ngay lập tức.

### C. Luồng Recommendation (Batch Processing)
1. `RecommendationEngineService` thức dậy mỗi 30 phút.
2. Quét dữ liệu `Campaign` của từng User.
3. Áp các Rule (Ví dụ: Nếu Campaign có 500 click mà 0 Conversion -> Sinh `HighTrafficLowCvr` Insight).
4. Lưu vào bảng `actionable_insights` với trạng thái `is_resolved = false`.
5. Dashboard FE gọi API `GET /api/v1/insights` hiển thị lên **Action Center**.

---

## 5. ERD - Sơ đồ Quan hệ Thực thể

```mermaid
erDiagram
    USERS ||--o{ CAMPAIGNS : creates
    CAMPAIGNS ||--o{ CLICK_EVENTS : tracks
    CAMPAIGNS ||--o{ CONVERSION_EVENTS : earns
    CAMPAIGNS ||--o{ ACTIONABLE_INSIGHTS : generates

    CAMPAIGNS {
        bigint id PK
        varchar tracking_slug UK
        bigint clicks
        bigint conversions
        decimal revenue
    }

    CLICK_EVENTS {
        uuid id PK
        bigint campaign_id FK
        varchar ip_address
        boolean is_unique
        timestamp created_at
    }

    CONVERSION_EVENTS {
        uuid id PK
        bigint campaign_id FK
        varchar order_id UK
        decimal order_amount
        decimal commission_amount
        enum status
        timestamp created_at
    }
```

---

## 6. API Endpoints Tổng hợp

| Method | URL | Auth | Mô tả |
| :--- | :--- | :--- | :--- |
| POST | `/api/v1/auth/register` | Public | Đăng ký |
| POST | `/api/v1/auth/login` | Public | Đăng nhập, nhận JWT |
| GET | `/api/v1/dashboard` | JWT | Tổng quan Dashboard (cached) |
| GET/POST/PUT/DELETE | `/api/v1/campaigns/**` | JWT | CRUD chiến dịch |
| GET | `/t/{slug}` | Public | Short-Link -> Redirect + Track Click |
| GET | `/api/v1/postback?slug=&order_id=&amount=` | Public | Merchant Postback ghi Conversion |
| GET | `/api/v1/insights` | JWT | Lấy danh sách cảnh báo Action Center |
| PUT | `/api/v1/insights/{id}/resolve` | JWT | Đánh dấu đã xử lý |
| POST | `/api/v1/insights/trigger-engine` | Public | Ép chạy Engine ngay (Dev/Test) |

---

## 7. Lưu ý cho Nhân sự Vận hành

1. **Redis**: Nếu Redis chết, Dashboard vẫn chạy (slow mode) nhưng Fraud Detection và Caching sẽ lỗi.
2. **RabbitMQ**: Có 2 Queue độc lập: `click-queue` và `conversion-queue`. Nếu nghẽn, số liệu UI sẽ trễ. Tuyệt đối không xóa Queue chưa xử lý hết.
3. **Postback Security**: Trong Production, nên thêm HMAC Signature hoặc IP Whitelist cho `/api/v1/postback` để chống giả mạo Conversion.
4. **Migration**: Hệ thống dùng `hibernate.ddl-auto=update`. Với Production, khuyến khích **Flyway** hoặc **Liquibase**.

---
*Tài liệu được soạn thảo bởi Antigravity AI - Hỗ trợ kiến trúc hệ thống Affiliate.*
