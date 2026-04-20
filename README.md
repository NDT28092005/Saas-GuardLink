# Affiliate System — Spring Boot Backend

Backend REST API cho SaaS Affiliate Management System.

---

## Yêu cầu
- Java 17+
- Maven 3.8+

---

## Chạy ứng dụng

```bash
# Development (có sample data)
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Production
mvn spring-boot:run
```

Sau khi chạy, truy cập:
- API: http://localhost:8080/api/v1
- H2 Console (dev): http://localhost:8080/h2-console

---

## API Endpoints

### Dashboard
| Method | URL | Mô tả |
|--------|-----|-------|
| GET | /api/v1/dashboard | Tổng quan: revenue, CVR, top campaigns |

### Campaigns
| Method | URL | Mô tả |
|--------|-----|-------|
| GET | /api/v1/campaigns | Tất cả campaigns (mặc định sort theo score) |
| GET | /api/v1/campaigns?sort=score | Sort theo performance score |
| GET | /api/v1/campaigns?search=notion | Tìm kiếm theo tên |
| GET | /api/v1/campaigns?platform=PARTNERSTACK | Lọc theo platform |
| GET | /api/v1/campaigns/{id} | Chi tiết campaign |
| POST | /api/v1/campaigns | Tạo campaign mới |
| PUT | /api/v1/campaigns/{id} | Cập nhật campaign |
| DELETE | /api/v1/campaigns/{id} | Xóa campaign |

### Metrics
| Method | URL | Mô tả |
|--------|-----|-------|
| POST | /api/v1/campaigns/{id}/click | Ghi nhận 1 click |
| POST | /api/v1/campaigns/{id}/conversion | Ghi nhận 1 conversion + revenue |

**Body ví dụ cho conversion:**
```json
{ "revenue": 59.99 }
```

### Link Health
| Method | URL | Mô tả |
|--------|-----|-------|
| GET | /api/v1/campaigns/dead-links | Danh sách links đã chết |
| POST | /api/v1/campaigns/{id}/check-link | Kiểm tra link của 1 campaign (async) |
| POST | /api/v1/campaigns/check-all-links | Kiểm tra tất cả links (async) |
| GET | /api/v1/campaigns/{id}/link-history | Lịch sử check link |

---

## Request body mẫu (tạo campaign)

```json
{
  "name": "Notion Affiliate",
  "url": "https://affiliate.notion.so/notion",
  "platform": "PARTNERSTACK",
  "category": "Productivity",
  "commissionRate": 50,
  "clicks": 1200,
  "conversions": 48,
  "revenue": 2880.00
}
```

## Response format

Tất cả responses đều theo format:
```json
{
  "success": true,
  "message": "...",
  "data": { ... },
  "timestamp": "2024-01-01T12:00:00"
}
```

---

## Platforms hỗ trợ
`PARTNERSTACK` `APPSUMO` `IMPACT` `SHAREASALE` `CJ_AFFILIATE` `REFERSION` `TAPFILIATE` `PADDLE` `GUMROAD` `OTHER`

---

## Performance Score

```
Score = CVR × 5 + (revenue/click) × 2 + commissionRate × 0.3
```

- ≥ 60 → HIGH (tốt)
- 30–59 → MEDIUM (trung bình)
- < 30 → LOW (cần tối ưu)

---

## Production: đổi sang PostgreSQL

Trong `application.properties`:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/affiliatedb
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.username=your_user
spring.datasource.password=your_password
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=update
```

Thêm dependency vào `pom.xml`:
```xml
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
    <scope>runtime</scope>
</dependency>
```
