# Kiến Trúc Hệ Thống: Affiliate SaaS System

Đây là tài liệu đúc kết kiến trúc và chức năng của toàn bộ dự án **Affiliate SaaS System** (Quản lý và Phân tích chiến dịch Tiếp thị liên kết). Dự án được triển khai bằng Java/Spring Boot (Backend) và UI thuần JS/CSS (Frontend).

## 1. Tổng Quan Kiến Trúc (Architecture Overview)

Hệ thống được thiết kế theo mô hình **Monolithic Architecture** kết hợp với **Single Page Application (SPA)** nhúng nội tuyến. Mặc dù là một cục (Monolithic), nhưng mã nguồn được rẽ lớp cực kỳ chặt chẽ qua các layer chuẩn của MVC và Service Repository Pattern. 

- **Presentation Layer (Frontend)**: Web Interface 100% Client-Side Render (Vanilla JS + Custom CSS) giao tiếp với server bằng Fetch API. Giao diện Đa Layer (Có màng bọc Login Overlay).
- **Security & Filter Layer**: `Spring Security` kết hợp `JWT Filter` chặn ngay tại cửa mọi Request chưa được xác thực.
- **Controller Layer (REST API)**: Lớp điều phối tiếp nhận Request dạng JSON và trả về JSON.
- **Service Layer (Logic Nghiệp Vụ)**: Nơi tính toán mọi thuật toán: Trí tuệ quy tắc cốt lõi (AI Rule-based), Ping Link ngầm, gom nhóm hiệu suất.
- **Data Access Layer (Repository/Hibernate)**: Ánh xạ Object tới cơ sở dữ liệu PostgreSQL (`Data Isolation`: Mỗi User chỉ truy cập dòng dữ liệu của mình).
- **Database**: PostgreSQL thông qua Docker. 

*(Quy trình chạy chuẩn: HTTP Request -> JWT Filter -> Controller -> Service -> Repository -> Database)*

---

## 2. Cấu Trúc Thư Mục & Vai Trò Code Files

### 2.1 Lõi Cấu Hình (Configuration)
- `pom.xml`: Quản lý thư viện hệ thống (Maven). Định nghĩa các Dependency cực quan trọng như Spring Web, Data JPA, PostgreSQL Driver, Spring Security, JJWT (phiên bản 0.11.5) và Lombok (phiên bản 1.18.38 để tương thích JDK cực mới).
- `src/main/resources/application.properties`: Cấu hình file môi trường. Thiết lập chuỗi kết nối DB, Server Port (8080) và JWT Secret/Timeout. 
- `AffiliateSystemApplication.java`: Hàm main() boot máy chủ Spring Boot.

### 2.2 Security (Bảo Mật & Xác Thực) - `com.affiliate.security`
- `SecurityConfig.java`: Kẻ gác cổng tối cao. Vô hiệu hóa tính năng CSRF cũ kĩ, bật cơ chế CORS để Web JS gọi được API, chỉ cho mở cửa với các Endpoint `/api/v1/auth/**`, còn lại bắt buộc khóa mã `authenticated()`.
- `JwtAuthenticationFilter.java`: Tấm lưới lọc (Filter). Mọi Request có gắn chuỗi `Authorization: Bearer <token>` đi qua, Filter này sẽ đem cân đo đong đếm xem Token thật hay giả.
- `JwtTokenProvider.java`: Nhà máy in thẻ. Ký phát Token khi đăng nhập thành công và dùng thuật toán giấu mật khẩu (HMAC-SHA256) để bóc tách ai đang giữ Token (Trích xuất User).
- `UserDetailsImpl.java` & `UserDetailsServiceImpl.java`: Công nhân đối chiếu dữ liệu của Spring Security, lục tìm Email dưới Database lên và đóng gói thành một danh tính bảo mật chuẩn.

### 2.3 Controllers (Điểm Gọi Cửa API) - `com.affiliate.controller`
- `AuthController.java`: API Public chứa 2 hòm thư: Đăng Nhập (`/login`) và Đăng Ký (`/register`). Trả về JWT Token.
- `CampaignController.java`: API Private. Phục vụ quản lý các Chiến Dịch (CRUD: Create, Read, Update, Delete) và móc báo cáo về Bảng Điều Khiển (Dashboard Summary).
- `AiAdvisorController.java`: API Private nhận tin nhắn Chat của khách và trả về dự đoán phân tích từ trợ lý AI.

### 2.4 Services (Bộ Não Xử Lý Nghiệp Vụ) - `com.affiliate.service`
- `CampaignService.java`: Cỗ máy quản lý khối tài sản riêng. Ở đây luôn có dòng hàm `getCurrentUserId()` để luôn đảm bảo User A chỉ thấy chiến dịch của User A. Nó tổng hợp doanh thu, đếm click, và sắp xếp danh sách chiến dịch theo `Performance Score`.
- `AiAdvisorService.java`: Bộ não ảo (Rule-Based Hybrid). Nhặt nguyên đống Data của người dùng truyền vào các bộ lọc do ta lập trình sẵn (High click low conversion = Cắn Ads quá đà; Potential = Tiềm năng cao ít Click) để mớm lời răn dạy khi người dùng đặt câu hỏi.
- `LinkCheckService.java`: Robot canh gác Link Affiliate (`@Scheduled`). Chạy ngầm đa luồng ping `HTTP HEAD` tới các Link 4 Tiếng/1 Lần để đảm bảo xem Link có chết (404/500) hay sống (LIVE), tự động đổi trạng thái hiển thị của Campaign trên frontend.

### 2.5 Models (Thực Thể Dữ Liệu) - `com.affiliate.model`
- `User.java`: Bảng `users`. Gồm Email, Password đã hăm-băm mã hóa, Role. Link quan hệ 1-Nhiều với Campaign.
- `Campaign.java`: Bảng `campaigns`. Cột xương sống của dự án gồm URL, Nền tảng, Trạng thái Link (LIVE/DEAD). Class này tự nhúng các phép toán tự sinh cực tinh vi: Hàm `getCvr()` và `getPerformanceScore()` nội tại để tránh phình to code chỗ khác.
- `LinkCheckResult.java`: Nhựt ký khám sức khỏe link, theo dõi Link này ngủm vào giờ nào để dễ điều tra.

### 2.6 DTOs (Gói Hành Lý Dữ Liệu) - `com.affiliate.dto`
- `ApiResponse.java`: Một Envelope bao bọc toàn bộ dữ liệu trả về theo quy chuẩn đồng bộ: `success, message, data, error`.
- `CampaignDto.java`: Phân mảnh các class để nhận Request từ UI và nhả Response xuống UI. Đảm nhiệm việc "Che giấu" bảng thực tế (`DashboardSummary`, `Request`, `Response`).
- Tương tự với gói con `dto/auth/`.

### 2.7 Frontend Client - `src/main/resources/static`
- `index.html`: Bộ code HTML duy nhất (SPA). Chứa giao diện Login Overlay làm mờ (Z-Index cao nhất) che mờ Tab giao diện app phía sau. Các Tab App đan xen chung vào HTML và được JS Ẩn/Hiện bằng Display.
- `css/style.css`: Hệ Design System tự viết tay (Glassmorphism effect, Gradient Night). Đóng hộp mọi components chuẩn SaaS tối tân (Card, Badge, Button, Chat Bubble).
- `js/app.js`: Bộ điều khiển Javascript. Xử lý hàm chặn `checkAuth()` để hiện/giấu thẻ Đăng Nhập. Xử lý Fetch có gắn Header Auth Token. Binding data từ server vào Table và giao diện Chat ảo của AI.

### 2.8 Config Cấu Hình Khác
- `DataSeeder.java`: Lớp tự động kích hoạt duy nhất một lần khi mở môi trường DEV. Tự tạo 1 Acc Admin và 4 chiến dịch đồ chơi bơm vào DB để bạn có ngay dữ liệu trải nghiệm trên Dashboard mà không cần tự nắn nót lập từng đơn một.
- `AsyncConfig.java`: Kích hoạt vòng lặp bất đồng bộ cho con Robot LinkCheckService chạy tách nền.

---

*Với thiết kế siêu gọn nhưng phân lớp vững chãi này, AffiliSaaS System có thể sẵn sàng vứt lên Docker / K8s và gánh scale traffic thoải mái trong môi trường SaaS (Đa người dùng - Multi-tenancy).*
