# TutorLink Backend

TutorLink Backend là dịch vụ REST và thời gian thực cho nền tảng gia sư TutorLink. Backend hỗ trợ tài khoản học viên và gia sư, tìm kiếm gia sư, bài đăng nhu cầu học/dạy, đơn ứng tuyển, đánh giá, nhắn tin, thông báo, thanh toán ví và các quy trình quản trị. Ứng dụng được xây dựng bằng Java 21 và Spring Boot, sử dụng PostgreSQL và Redis.

## Repository liên quan

- **Frontend:** [tutorlink-fe](https://github.com/ngviet291/tutorlink-fe)
- **Collection Bruno để kiểm thử API:** [document-api-tutorlink](https://github.com/ngviet291/document-api-tutorlink)

## Chức năng của backend

- Cung cấp API HTTP phiên bản `/api/v1` cho xác thực, hồ sơ, môn học, bài đăng, đơn ứng tuyển, đánh giá, trò chuyện, thông báo, thanh toán và thống kê.
- Lưu dữ liệu tài khoản và hoạt động marketplace trong PostgreSQL. Tiện ích mở rộng pgvector và kho vector Spring AI phục vụ ghép nối ngữ nghĩa và gợi ý.
- Dùng Redis lưu trạng thái refresh token, thu hồi token, mã xác minh email, dữ liệu cache và hàng đợi hết hạn đơn ứng tuyển.
- Phát sự kiện trò chuyện và thông báo theo thời gian thực qua WebSocket/STOMP.
- Tích hợp Gemini cho chatbot và các tác vụ AI, Ollama để tạo embedding, Cloudinary để lưu media, SMTP để gửi email, VietQR và callback thanh toán, cùng API công khai về tỉnh/thành Việt Nam.
- Kết nối frontend qua HTTP và WebSocket. Cấu hình domain được phép truy cập bằng `CORS_ALLOWED_ORIGINS`; URL chuyển hướng và callback thanh toán dùng các biến tương ứng bên dưới.

## Công nghệ và kiến trúc

| Hạng mục | Công nghệ triển khai |
|---|---|
| Ngôn ngữ/runtime | Java 21; Maven Wrapper; Maven 3.9 trong Docker build |
| Framework | Spring Boot 4.1.1 |
| Lưu trữ dữ liệu | Spring Data JPA / Hibernate; PostgreSQL JDBC; pgvector và Spring AI pgvector store |
| Cache và trạng thái tạm | Spring Data Redis, Spring Cache, Caffeine |
| Bảo mật | Spring Security OAuth2 Resource Server, custom JWT decoder, Nimbus JOSE JWT, Spring Security Crypto |
| API và kiểm tra dữ liệu | Spring MVC, Jakarta Bean Validation, springdoc OpenAPI 2.8.5 |
| Thời gian thực | Spring WebSocket, STOMP, SockJS |
| AI | Spring AI 2.0.1, Google GenAI (Gemini 2.5 Flash), embedding Ollama (mặc định `bge-m3`) |
| Tích hợp khác | Cloudinary, Spring Mail (Gmail SMTP), VietQR, callback MoMo/ZaloPay, API tỉnh/thành |
| Đóng gói | Docker multi-stage build; Docker Compose |

Mã nguồn được tổ chức theo tính năng nghiệp vụ trong `org.group3.tutorlink.features`, ví dụ `auth`, `user`, `post`, `application`, `payment` và `chat`. Hạ tầng dùng chung nằm trong `common`.

```mermaid
flowchart LR
  FE[Frontend] -->|HTTP /api/v1, Bearer JWT| C[Controllers]
  FE -->|WebSocket /api/ws| WS[STOMP handlers]
  C --> S[Feature services]
  S --> R[Spring Data repositories]
  R --> DB[(PostgreSQL + pgvector)]
  S --> REDIS[(Redis)]
  S --> EXT[Email, Cloudinary, payments, AI, locations]
  S --> EVT[Domain events]
  EVT --> WS
```

Luồng xử lý thông thường đi qua controller, service của tính năng, repository và entity JPA. Controller nhận/gửi DTO; MapStruct chuyển đổi giữa entity và DTO. `common.security` chứa bảo mật REST và WebSocket, `common.config` chứa cấu hình hạ tầng, còn `common.exception.GlobalExceptionHandler` chuyển lỗi ứng dụng và lỗi kiểm tra dữ liệu thành phản hồi HTTP. Một số luồng phát domain event để xử lý bất đồng bộ email, thông báo hoặc sự kiện thời gian thực.

## Tài liệu API

Context path của API là `/api`; các đường dẫn bên dưới được tính tương đối từ context path này. Ví dụ, đăng nhập là `POST http://localhost:8080/api/v1/auth/login`. OpenAPI tại `/api/v3/api-docs`, Swagger UI tại `/api/swagger-ui/index.html`.

Các endpoint không được khai báo công khai trong `common.security.rest.SecurityConfig` cần header hợp lệ `Authorization: Bearer <accessToken>`. Quyền được kiểm tra ở method và qua kiểm tra quyền sở hữu. Các authority trong mã nguồn gồm `STUDENT`, `TUTOR` và `ADMIN`. Những endpoint hồ sơ/công khai được ghi chú bên dưới; Swagger cung cấp schema DTO và tham số đầy đủ của từng endpoint.

### Xác thực (`/v1/auth`)

| Method và đường dẫn | Mục đích / quyền truy cập | Request và response |
|---|---|---|
| `POST /login` | Đăng nhập; công khai | JSON `LoginRequest` (`email`, `password`); trả về `ApiResponse<AuthenticateResponse>` |
| `POST /register/verification-code` | Gửi mã đăng ký; công khai | JSON chứa email; trả `204` nếu thành công |
| `POST /register/student` | Đăng ký học viên; công khai | JSON `RegisterStudentRequest`; trả `201` và thông tin xác thực |
| `POST /register/tutor` | Đăng ký gia sư; công khai | Multipart gồm phần JSON `data` và các tệp `certificates` không bắt buộc; trả `201` và thông tin xác thực |
| `POST /refresh-token` | Làm mới token; công khai | JSON `RefreshTokenRequest`; trả về thông tin xác thực |
| `POST /logout` | Thu hồi refresh token; route công khai | JSON `LogoutRequest`; trả `ApiResponse<Void>` |
| `POST /forgot-password`, `POST /reset-password` | Khôi phục mật khẩu; công khai | DTO JSON tương ứng; trả `204` |
| `POST /introspect` | Kiểm tra trạng thái token | JSON `IntrospectRequest`; trả `ApiResponse<IntrospectResponse>` |
| `PUT /change-password` | Đổi mật khẩu hiện tại | JSON `ChangePasswordRequest`; trả `ApiResponse<Void>` |

Ví dụ request đăng nhập:

```json
{"email":"student@example.com","password":"your-password"}
```

Trường `data` trong response đăng nhập thành công theo DTO `AuthenticateResponse`, gồm `accessToken`, `refreshToken`, `tokenType` (mặc định `Bearer`), `expiresIn` và `user` (`BaseUserResponse`). Đối tượng `ApiResponse` bọc thêm mã và thông điệp của thao tác. Mật khẩu được mã hóa qua `PasswordEncoder` của Spring Security; đăng ký cần mã xác minh email lưu trong Redis. Tệp chứng chỉ gia sư là tùy chọn, tối đa năm tệp, mỗi tệp 5 MB theo kiểm tra của endpoint đăng ký.

### Marketplace và tài khoản

| Nhóm đường dẫn | Các thao tác chính | Quyền truy cập |
|---|---|---|
| `/v1/users` | Xem/cập nhật `/me`, avatar, hồ sơ gia sư; hồ sơ công khai; tìm kiếm/xem gia sư nổi bật; quản trị danh sách, duyệt và trạng thái người dùng | GET hồ sơ công khai/tìm kiếm/danh sách nổi bật được mở công khai; cập nhật hồ sơ cần đăng nhập; quản trị dùng `ADMIN`; hồ sơ và chứng chỉ gia sư dùng `TUTOR` |
| `/v1/users/me/certificates`, `/v1/admin/certificates` | Gia sư tải lên/xem/xóa chứng chỉ; quản trị xem danh sách chờ và duyệt | Kiểm tra role gia sư hoặc quản trị |
| `/v1/subjects` | Liệt kê/xem, tạo/cập nhật/xóa môn học | GET công khai; thao tác ghi cần `ADMIN` |
| `/v1/posts` | Tạo, xem, cập nhật, đóng, xóa, gợi ý và quản trị bài đăng; xem đơn ứng tuyển | Một số GET danh sách/chi tiết công khai theo cấu hình bảo mật; thao tác người dùng cần đăng nhập; thao tác quản trị dùng `ADMIN` khi được quy định |
| `/v1/applications` | Ứng tuyển, xem đơn của mình, xem chi tiết, chọn/bỏ chọn, xác nhận/từ chối, hoàn tất, hủy, xử lý tranh chấp và xếp hạng ứng viên | Thao tác học viên/gia sư cần đăng nhập và đúng quyền sở hữu; xem/xử lý quản trị dùng `ADMIN` |
| `/v1/favorites` | Thêm/xóa/xem gia sư yêu thích | Cần đăng nhập |
| `/v1/reviews`, `/v1/review-complaints` | Tạo/sửa/xem đánh giá, gửi hoặc xử lý khiếu nại | Quy tắc học viên tạo đánh giá, gia sư khiếu nại và quản trị xử lý được kiểm tra trong service |
| `/v1/addresses` | Liệt kê tỉnh/thành và phường/xã theo mã tỉnh | GET công khai; tham số đường dẫn tra cứu phường/xã là `{code}` |

### Giao tiếp, trợ lý và theo dõi

| Nhóm đường dẫn | Các thao tác chính | Quyền truy cập |
|---|---|---|
| `/v1/chat` | Tạo/xem kênh, xem kênh/tin nhắn, tìm kênh với người dùng, đánh dấu đã đọc, đếm tin chưa đọc | Cần đăng nhập; kiểm tra người tham gia kênh |
| `/v1/notifications` | Liệt kê, đánh dấu một/tất cả đã đọc, đếm chưa đọc | Cần đăng nhập; người dùng chỉ xem thông báo của mình |
| `/v1/chatbot` | Gửi tin nhắn, xem danh sách hội thoại/tin nhắn, xóa hội thoại | `POST /messages` cho phép khách; các thao tác hội thoại dùng danh tính đăng nhập tùy theo nghiệp vụ endpoint |
| `/v1/upload-media/{chat-channel-id}/{media-type}` | Tải media cho chat | Cần đăng nhập và được kiểm tra quyền với kênh chat |
| `/v1/tracking/events` | Gửi sự kiện từ client | POST công khai |
| WebSocket `/api/ws` | Nhắn tin SockJS/STOMP; destination ứng dụng `/app`, broker `/topic` và `/queue`, destination theo user `/user` | Xác thực STOMP được kiểm tra bởi inbound channel interceptor |

### Thanh toán và báo cáo

| Nhóm đường dẫn | Các thao tác chính | Quyền truy cập |
|---|---|---|
| `/v1/payments` | Số dư/nạp ví, thanh toán đơn ứng tuyển, lịch sử/chi tiết giao dịch, rút tiền, hoàn tiền, báo giá/cấu hình phí, thống kê doanh thu | Thao tác ví gia sư và quản trị được kiểm tra role; giao dịch cá nhân có kiểm tra quyền sở hữu |
| `/v1/banks` | Liệt kê thông tin ngân hàng hỗ trợ | Endpoint đọc; tra cứu ngân hàng VietQR có cache |
| `/v1/statistics` | Doanh thu, chuỗi đơn được chấp nhận, gia sư nổi bật | `ADMIN` |
| `/vqr` | Tạo token VietQR và nhận callback đồng bộ giao dịch ngân hàng | Khi bật VietQR, callback dùng thông tin xác thực/JWT riêng |

Một số endpoint thanh toán tiêu biểu: `GET /v1/payments/wallet/balance`, `POST /v1/payments/wallet/top-up`, `POST /v1/payments/applications/{id}/pay`, `POST /v1/payments/wallet/withdraw` và `GET /v1/payments/history`. Tham số truy vấn và request body tùy endpoint; xem Swagger hoặc DTO request trong controller để biết chính xác. Callback MoMo và ZaloPay cũng được khai báo là endpoint POST công khai trong cấu hình bảo mật REST.

Các thao tác thành công thường trả về `ApiResponse<T>`; endpoint tải tệp và một số thao tác không có nội dung dùng HTTP status được khai báo riêng. Global exception handler trả lỗi có cấu trúc gồm status, thông điệp, thời điểm và đường dẫn request. Các status thường gặp: `200`, `201`, `204`, `400` khi dữ liệu không hợp lệ, `401` khi thiếu/sai thông tin xác thực, `403` khi không đủ quyền và `404` khi không tìm thấy tài nguyên.

## Xác thực và phân quyền

Đăng nhập trả về access JWT đã ký và refresh token. Custom resource-server decoder xác thực access token; role được đọc thành authority mà không có tiền tố `SCOPE_` mặc định của Spring. Redis lưu refresh token và danh sách token theo người dùng để hỗ trợ làm mới và thu hồi khi đăng xuất. ID của access token cũng được đưa vào blacklist Redis khi bị thu hồi. Thời hạn cấu hình tính bằng giây: access token `JWT_EXPIRATION`, refresh token `JWT_REFRESH_EXPIRATION` và thời gian cho phép refresh `JWT_REFRESHABLE_DURATION`.

Đăng ký gửi mã xác minh email sáu chữ số có thời hạn (mặc định TTL 600 giây, chờ gửi lại 60 giây, tối đa năm lần nhập sai) và xác minh trước khi tạo tài khoản. Khôi phục mật khẩu dùng email. Các origin CORS được cấu hình bằng `CORS_ALLOWED_ORIGINS`.

```mermaid
sequenceDiagram
  participant Client
  participant API
  participant Redis
  participant DB as PostgreSQL
  Client->>API: POST /api/v1/auth/login (email, password)
  API->>DB: Tải tài khoản và mật khẩu đã mã hóa
  API->>API: Kiểm tra mật khẩu và ký access JWT
  API->>Redis: Lưu trạng thái refresh token
  API-->>Client: accessToken, refreshToken, expiresIn, user
  Client->>API: Request cần xác thực kèm Bearer accessToken
  API->>API: Giải mã token, kiểm tra thu hồi và authority
```

## Dữ liệu và quy trình nghiệp vụ

Các entity chính gồm người dùng và hồ sơ theo vai trò học viên/gia sư/quản trị; lịch rảnh, hồ sơ môn học và chứng chỉ gia sư; môn học và bài đăng; đơn ứng tuyển; đánh giá và khiếu nại; kênh/tin nhắn chat; thông báo; ví, giao dịch, cấu hình phí ghép nối và báo cáo doanh thu; nhật ký hệ thống và sự kiện người dùng. Quan hệ JPA và khóa ngoại được khai báo trong entity. Embedding được lưu riêng trong bảng pgvector `tutor_vector_store` để tìm kiếm ngữ nghĩa.

```mermaid
erDiagram
  USER ||--o| STUDENT : profile
  USER ||--o| TUTOR : profile
  USER ||--o{ POST : creates
  POST ||--o{ APPLICATION : receives
  USER ||--o{ APPLICATION : submits
  APPLICATION ||--o| REVIEW : may_produce
  USER ||--o| WALLET : owns
  WALLET ||--o{ TRANSACTION : records
  USER ||--o{ NOTIFICATION : receives
```

Quy trình marketplace chính: học viên hoặc gia sư tạo bài đăng nhu cầu học/dạy, bên còn lại gửi đơn ứng tuyển, chủ bài đăng chọn đơn, rồi hai bên xác nhận/hoàn tất hoặc hủy. Payment service xử lý phí ghép nối, nạp/rút ví và trạng thái thanh toán/hoàn tiền. Đơn sắp hết hạn được đưa vào hàng đợi Redis và các scheduled job định kỳ đối soát. Gợi ý gia sư và bài đăng kết hợp hồ sơ, môn học, khu vực, học phí, độ tin cậy/đánh giá, độ mới và tín hiệu ngữ nghĩa; embedding dùng Ollama và pgvector.

Hibernate quản lý schema qua `SPRING_JPA_HIBERNATE_DDL_AUTO` (mặc định `update`). Dự án không có cấu hình Flyway hoặc Liquibase. Mã nguồn có `src/main/resources/data/seed-data.json`, `ward_locations.json` và dữ liệu alias tìm kiếm phục vụ các chức năng tra cứu/seed; `run-server.bat` không có lệnh riêng để nạp dữ liệu ban đầu. Docker lưu dữ liệu PostgreSQL, Redis và Ollama trong named volume.

## Dịch vụ bên ngoài

| Dịch vụ | Mục đích | Cấu hình |
|---|---|---|
| Gemini / Google GenAI | Chatbot và các tác vụ văn bản AI (Gemini 2.5 Flash) | `GEMINI_API_KEY` |
| Ollama | Tạo embedding cho tính năng ngữ nghĩa; launcher Compose mặc định tải `bge-m3` | `OLLAMA_BASE_URL`, `OLLAMA_EMBEDDING_MODEL`, có thể truyền tên model cho launcher |
| PostgreSQL + pgvector | Dữ liệu quan hệ và kho vector | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS` |
| Redis | Cache, trạng thái xác thực và hàng đợi hết hạn | `REDIS_HOST`, `REDIS_PASSWORD`, `REDIS_SSL_ENABLED` |
| Gmail SMTP | Email xác minh, đặt lại mật khẩu và thông báo | `MAIL_USERNAME`, `MAIL_PASSWORD` |
| Cloudinary | Lưu media người dùng và chat | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` |
| VietQR | Nạp ví bằng QR và callback đồng bộ giao dịch; bật/tắt bằng `VIETQR_ENABLED` | Các biến tài khoản VietQR, ngân hàng và callback bên dưới |
| MoMo / ZaloPay | Callback cổng thanh toán; `application.properties` có cấu hình sandbox mặc định và cho phép ghi đè qua môi trường | `PAYMENT_IPN_BASE_URL`, `PAYMENT_REDIRECT_URL` và biến của nhà cung cấp khi triển khai |
| Provinces Open API | Tra cứu tỉnh/thành và phường/xã | `APP_ADDRESS_PROVINCES_API_BASE_URL` |

## Cấu hình môi trường

Tạo `.env` từ file mẫu trong repository rồi điền thông tin xác thực và cấu hình theo môi trường triển khai. Không commit secret. `.env.example` là tài liệu tham chiếu cấu hình và không được chỉnh sửa trong thay đổi tài liệu này.

| Biến | Mục đích / yêu cầu |
|---|---|
| `SPRING_PROFILES_ACTIVE`, `CORS_ALLOWED_ORIGINS` | Profile và origin trình duyệt; file mẫu có giá trị mặc định cho local. |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS`, `SPRING_JPA_HIBERNATE_DDL_AUTO` | Kết nối PostgreSQL và chế độ quản lý schema Hibernate. Cần cấu hình khi không dùng giá trị mặc định; Compose đặt host service là `postgres`. |
| `JWT_SECRET`, `JWT_EXPIRATION`, `JWT_REFRESH_EXPIRATION`, `JWT_REFRESHABLE_DURATION` | Secret ký JWT và thời hạn token. Hãy đặt secret riêng, đủ mạnh khi triển khai. |
| `REDIS_HOST`, `REDIS_PASSWORD`, `REDIS_SSL_ENABLED` | Kết nối Redis. Redis cần thiết cho xác thực và các chức năng lưu trạng thái. |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Thông tin Gmail SMTP; cần cho xác minh email và khôi phục mật khẩu. |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Thông tin Cloudinary; cần cho thao tác media từ xa. |
| `GEMINI_API_KEY`, `OLLAMA_BASE_URL`, `OLLAMA_EMBEDDING_MODEL`, `OLLAMA_PULL_MODEL_STRATEGY` | API key AI và cấu hình embedding. Ollama mặc định dùng `bge-m3` tại cổng local `11434`. |
| `APP_ADDRESS_PROVINCES_API_BASE_URL` | URL gốc API tra cứu địa chỉ; file mẫu dùng provinces.open-api.vn. |
| `PAYMENT_DEFAULT_LIMIT`, `PAYMENT_MAX_LIMIT`, `PAYMENT_COMMISSION_RATE` | Phân trang thanh toán và tỷ lệ hoa hồng. |
| `PAYMENT_IPN_BASE_URL`, `PAYMENT_REDIRECT_URL` | URL callback công khai của backend và URL frontend sau thanh toán. |
| `VIETQR_ENABLED`, `VIETQR_BASE_URL`, `VIETQR_USERNAME`, `VIETQR_PASSWORD`, `VIETQR_BANK_CODE`, `VIETQR_BANK_ACCOUNT`, `VIETQR_ACCOUNT_NAME` | Bật VietQR và cấu hình merchant/ngân hàng. File mẫu bật sẵn; cần điền thông tin hợp lệ. |
| `VIETQR_CALLBACK_USERNAME`, `VIETQR_CALLBACK_PASSWORD`, `VIETQR_CALLBACK_JWT_SECRET`, `VIETQR_CALLBACK_TOKEN_TTL_SECONDS` | Xác thực callback VietQR; secret ký callback tách biệt với secret JWT người dùng. |
| `APP_VERSION` | Tag image backend dùng bởi Compose, mặc định `latest`. |

Ứng dụng cũng nhận các biến MoMo/ZaloPay như `MOMO_BASE_URL`, `MOMO_PARTNER_CODE`, `MOMO_ACCESS_KEY`, `MOMO_SECRET_KEY`, `ZALOPAY_BASE_URL`, `ZALOPAY_APP_ID`, `ZALOPAY_KEY1` và `ZALOPAY_KEY2`. Các biến này không có trong `.env.example`, nhưng `application.properties` đặt giá trị sandbox mặc định. Khi triển khai, cấu hình giá trị thật qua môi trường runtime. Không chép secret từ `.env` vào tài liệu.

## Cài đặt và chạy

Yêu cầu: Windows với PowerShell hoặc Command Prompt, Docker Desktop đã cài và đang chạy, cùng file `.env` đã cấu hình. Tại thư mục gốc repository, tạo file `.env` bằng lệnh:

```powershell
copy .env.example .env
```

Điền các thông tin cần thiết vào `.env`, sau đó chạy backend bằng:

```powershell
.\run-server.bat
```

Batch file chuyển về thư mục repository, kiểm tra Docker đã cài và đang chạy, đồng thời dừng nếu chưa có `.env`. Script tải image Compose `postgres`, `redis`, `ollama` và `backend`; khởi động PostgreSQL, Redis và Ollama; kiểm tra Ollama mỗi 5 giây trong tối đa 5 phút; tải model embedding (mặc định `bge-m3`, có thể đổi bằng đối số đầu tiên của batch file); rồi khởi động backend. Cuối cùng, script chờ phím và theo dõi log backend. Lần chạy đầu có thể mất vài phút để tải image và model. Backend mở cổng `8080`, PostgreSQL mở `5432`; Redis và Ollama được backend truy cập qua mạng Compose, Ollama lắng nghe tại cổng container `11434`.

## Docker và triển khai

`docker-compose.yml` định nghĩa bốn service: PostgreSQL (`pgvector/pgvector:pg17`), Redis (`redis:7-alpine`, yêu cầu mật khẩu), Ollama (`ollama/ollama:latest`) và backend (image `ngphthinh/tutorlink-be:${APP_VERSION:-latest}`, có thể build từ Dockerfile đi kèm). Compose ánh xạ PostgreSQL `5432:5432` và backend `8080:8080`; Redis và Ollama không publish cổng ra host. Các service tìm thấy nhau qua tên DNS Compose `postgres`, `redis` và `ollama`. Backend chờ health check của PostgreSQL, Redis và Ollama. Dữ liệu của PostgreSQL, Redis, Ollama được lưu trong named volume `pgdata`, `redisdata` và `ollama`.

Backend container được build hai giai đoạn bằng Maven 3.9 / Temurin 21 và chạy trên Temurin 21 JRE với user không đặc quyền `appuser`. Docker build bỏ qua test. Health check backend gọi `/api/actuator/health` sau thời gian khởi động 120 giây; PostgreSQL kiểm tra `pg_isready`, Redis kiểm tra `PING` có xác thực, Ollama kiểm tra `ollama list`. `docker-compose.gpu.yml` là cấu hình Compose bổ sung tùy chọn, yêu cầu toàn bộ thiết bị NVIDIA GPU cho Ollama. Khi triển khai, đặt thông tin xác thực riêng, JWT secret mạnh, CORS origin production, URL callback thanh toán công khai và cấu hình schema phù hợp.

## Kiểm thử

Dự án dùng Spring Boot Starter Test và JUnit 5. Hiện có một test `@SpringBootTest` kiểm tra tải context (`TutorlinkBeApplicationTests`); chưa có cấu hình database riêng cho test hoặc báo cáo độ bao phủ được lưu trong repository. Quá trình build Docker chủ động bỏ qua test.

Chạy bộ test bằng Maven Wrapper trên Windows:

```powershell
.\mvnw.cmd test
```

Test tải context sử dụng kết nối PostgreSQL/Redis của ứng dụng, vì vậy cần các service này và cấu hình môi trường bắt buộc để test chạy thành công.

## Khắc phục sự cố

- **Không tìm thấy Docker hoặc Docker chưa chạy:** mở Docker Desktop rồi chạy lại `.\run-server.bat`; launcher kiểm tra cả Docker CLI và daemon.
- **Launcher báo thiếu `.env`:** tạo file theo lệnh ở trên và điền cấu hình cần thiết.
- **PostgreSQL không kết nối hoặc khởi động được:** kiểm tra cổng `5432` chưa bị chiếm và thông tin database khớp cấu hình Compose. Dữ liệu PostgreSQL nằm trong `pgdata` và vẫn còn sau khi tạo lại container.
- **Backend không kết nối Redis:** kiểm tra `REDIS_HOST`/`REDIS_PASSWORD`; trong Compose, host backend được đặt thành `redis`. Service Redis yêu cầu mật khẩu.
- **JWT không hợp lệ:** kiểm tra `JWT_SECRET` được cấu hình nhất quán và đủ mạnh; thời hạn access/refresh tính bằng giây. JWT callback VietQR dùng `VIETQR_CALLBACK_JWT_SECRET` riêng.
- **Ollama hoặc khởi tạo vector chậm/lỗi:** chờ tối đa 5 phút theo launcher, bảo đảm Ollama có thể tải model và có dung lượng lưu trữ; kiểm tra PostgreSQL đang dùng image pgvector. Model được lưu trong volume `ollama`.
- **Trùng cổng:** giải phóng cổng host `8080` (backend) hoặc `5432` (PostgreSQL), hoặc điều chỉnh port mapping Compose theo môi trường.
- **Gọi email, media, AI hoặc thanh toán thất bại:** kiểm tra thông tin xác thực nhà cung cấp và kết nối ra ngoài. VietQR được điều khiển bởi `VIETQR_ENABLED`; callback thanh toán local phải truy cập được từ nhà cung cấp và dùng URL callback có context path `/api`.
- **Lỗi schema:** kiểm tra `SPRING_JPA_HIBERNATE_DDL_AUTO` và log PostgreSQL. Dự án dùng Hibernate để quản lý schema, không có migration Flyway/Liquibase.
- **Health check chưa sẵn sàng:** chờ hết 120 giây khởi động của backend trong Compose và kiểm tra `/api/actuator/health` trả về thành công.
