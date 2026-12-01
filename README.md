# TutorLink Backend

Backend Spring Boot cho TutorLink. Docker Compose chạy backend cùng PostgreSQL, Redis và Ollama.

## Yêu cầu

- Windows 10/11 đã cài và đang chạy Docker Desktop
- Tài khoản Docker Hub có quyền truy cập image `ngphthinh/tutorlink-be`
- File `.env` đã cấu hình trong thư mục dự án
- Kết nối Internet trong lần chạy đầu để tải Docker image và model Ollama

## Cấu hình môi trường

Tạo file `.env` ở thư mục gốc dự án và điền cấu hình triển khai ứng dụng. Tối thiểu cần cấu hình thông tin cơ sở dữ liệu (`DB_NAME`, `DB_USER`, `DB_PASS`), mật khẩu Redis (`REDIS_PASSWORD`) và các secret/API key mà ứng dụng yêu cầu. Không commit thông tin đăng nhập thật lên Git hoặc chia sẻ công khai.
```env
SPRING_PROFILES_ACTIVE=dev  
CORS_ALLOWED_ORIGINS=http://localhost:5173

DB_HOST=localhost
DB_PORT=5432
DB_NAME=tutorlink-be
DB_USER=sa
DB_PASS=sapassword
SPRING_JPA_HIBERNATE_DDL_AUTO=update


CLOUDINARY_CLOUD_NAME=
CLOUDINARY_API_KEY=
CLOUDINARY_API_SECRET=

JWT_SECRET=
JWT_EXPIRATION=3600
JWT_REFRESH_EXPIRATION=604800
JWT_REFRESHABLE_DURATION=1209600

MAIL_USERNAME=
MAIL_PASSWORD=

REDIS_HOST=localhost
REDIS_SSL_ENABLED=false
REDIS_PASSWORD=sapassword

GEMINI_API_KEY=

APP_ADDRESS_PROVINCES_API_BASE_URL=https://provinces.open-api.vn/api/v2

PAYMENT_DEFAULT_LIMIT=10
PAYMENT_MAX_LIMIT=50
PAYMENT_COMMISSION_RATE=0.20


PAYMENT_IPN_BASE_URL=
PAYMENT_REDIRECT_URL=


VIETQR_ENABLED=true
VIETQR_BASE_URL=
VIETQR_USERNAME=
VIETQR_PASSWORD=
VIETQR_BANK_CODE=
VIETQR_BANK_ACCOUNT=
VIETQR_ACCOUNT_NAME=


VIETQR_CALLBACK_USERNAME=
VIETQR_CALLBACK_PASSWORD=

VIETQR_CALLBACK_JWT_SECRET=
VIETQR_CALLBACK_TOKEN_TTL_SECONDS=300

OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_EMBEDDING_MODEL=bge-m3
OLLAMA_PULL_MODEL_STRATEGY=when_missing

APP_VERSION=latest
```
Compose dùng biến `APP_VERSION` để chọn tag của backend image, mặc định là `latest`. Nếu muốn dùng tag khác, đặt `APP_VERSION=your-tag` trong môi trường trước khi chạy hoặc sửa tag image trong `docker-compose.yml`.

Model embedding Ollama mặc định là `bge-m3`. Tên model cần khớp với `OLLAMA_EMBEDDING_MODEL` trong `.env` (hoặc giá trị mặc định trong `application.properties`).

## Khởi động trên Windows

Mở Command Prompt tại thư mục dự án và chạy:

```bat
run-server.bat
```

Script sẽ tải Docker image, khởi động PostgreSQL, Redis và Ollama, chờ Ollama sẵn sàng, tải model embedding, sau đó mới khởi động backend. Lần chạy đầu có thể mất nhiều thời gian vì model có dung lượng vài GB. Model và dữ liệu cơ sở dữ liệu được lưu trong Docker volume và giữ lại qua các lần khởi động container.

Muốn tải model khác, truyền tên model Ollama khi chạy:

```bat
run-server.bat nomic-embed-text
```

Nếu dùng model khác, hãy đặt `OLLAMA_EMBEDDING_MODEL` trong `.env` cùng tên để ứng dụng sử dụng đúng model đã tải.

## Endpoint và log

- API: <http://localhost:8080>
- Kiểm tra trạng thái: <http://localhost:8080/api/actuator/health>
- Log backend: `docker compose logs -f backend`
- Log tất cả service: `docker compose logs -f`

## Dừng service

```bat
docker compose down
```

Lệnh này dừng và xóa container nhưng giữ lại các volume dữ liệu. Để xóa cả volume và dữ liệu cơ sở dữ liệu/model, chạy `docker compose down -v`.

## Tùy chọn GPU

File `docker-compose.gpu.yml` cấu hình Ollama sử dụng GPU NVIDIA. Chỉ dùng khi Docker đã được cấu hình để truy cập GPU NVIDIA:

```bat
docker compose -f docker-compose.yml -f docker-compose.gpu.yml up -d
```

File `run-server.bat` mặc định chạy cấu hình tương thích CPU.
