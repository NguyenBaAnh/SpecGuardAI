# SpecGuardAI Phase 15 — Kiểm thử, bảo mật và triển khai

Bản cập nhật 0.15.0 cho dự án đã ghép Phase 11–14. Đây là gói ghi đè có chọn lọc, không phải dự án độc lập. Giải nén ZIP, copy **thư mục SpecGuardAI** vào thư mục cha của dự án đang làm, chọn ghi đè các tệp trùng. Không thay tệp .env, cơ sở dữ liệu, GitHub token, cấu hình Gemini trong DB hoặc kết quả đánh giá Phase 14.

## 1. Chuẩn bị trên Windows
1. Mở Docker Desktop, chờ Engine running; dùng Linux containers.
2. Mở PowerShell tại thư mục SpecGuardAI (nơi có .env, backend và frontend).
3. Nếu đang chạy Vite bằng npm run dev trên cổng 5173 thì dừng terminal đó bằng Ctrl+C. Không cần xóa .env hoặc GEMINI_API_KEY.
4. Kiểm tra `docker compose version`. Nếu lệnh `up --wait` không hỗ trợ thì cập nhật Docker Desktop.
5. Nếu đang có DB đang chạy, sao lưu trước khi rebuild:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\phase15\backup-db.ps1
```

Sao lưu ghi vào backups/; không commit hoặc gửi file dump vì chứa dữ liệu và bí mật đã mã hóa. Chỉ chạy SETUP_ENV.ps1 nếu dự án chưa từng có .env. Không thay JWT_SECRET, SECRET_ENCRYPTION_KEY hay mật khẩu DB/RabbitMQ của volume hiện có.

## 2. Khởi động toàn bộ hệ thống
Chạy START_PHASE15.bat bằng double-click, hoặc trong PowerShell:

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml config -q
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build --wait --wait-timeout 240
docker compose -f docker-compose.yml -f docker-compose.frontend.yml ps
Invoke-RestMethod http://localhost:5173/health
```

Mở http://localhost:5173 (UI) và http://localhost:8080/health (backend cục bộ). Mong đợi `status=UP`, version 0.15.0. PostgreSQL host vẫn 5433, RabbitMQ vẫn 5672/15672 trên loopback. Tên volume pg_data, rabbit_data và tên dịch vụ giữ nguyên.
Nếu Docker Desktop báo cổng 5173 đang dùng, hãy dừng Vite cũ. Nếu lỗi build hãy kiểm tra mạng Docker và log. Không dùng down -v.

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml logs --tail=100 backend
docker compose -f docker-compose.yml -f docker-compose.frontend.yml logs --tail=100 frontend
```

## 3. Chạy kiểm thử HTTP
Không cần hỏi email, password, key hoặc gọi Gemini. Mặc định chỉ kiểm tra đọc và auth bị chặn.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\SMOKE_PHASE15.ps1
```

Mong đợi 5 PASS. Muốn chạy đủ 15 ca (tạo duy nhất một tài khoản QA ngẫu nhiên không có quyền tạo dự án), sử dụng môi trường thử nghiệm:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\SMOKE_PHASE15.ps1 -Write
```

Kết quả: test-results/http-smoke.json. Không thay đổi tài khoản đang dùng, không tự xóa QA. Chạy một lần, tránh liên tục vì đã có rate limit. HTTP 429: đợi tối thiểu 60 giây rồi thử lại. Để kiểm tra nghiệp vụ spec/PR thực tế tiếp tục dùng SMOKE_API.ps1 và các bước Phase 13.
## 4. Chạy test source
Nếu cần JDK 21 + Maven 3.9+ + Node.js 22.12+ + Python 3.11+ trên Windows:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\RUN_TESTS_PHASE15.ps1
```

Docker phải đang chạy vì hai bài integration tạo PostgreSQL Testcontainers độc lập. Không cần sửa .env. Nếu bạn chỉ có Docker Desktop thì dùng bước 2/3 và chạy workflow trên GitHub để có JUnit + JaCoCo.
- JaCoCo: backend/target/site/jacoco/index.html (coverage mã backend được chạy trong suite, KHÔNG phải coverage kho PR bên ngoài).
- JUnit: backend/target/surefire-reports/
- Frontend: npm ci, npm test, npm run build, npm audit.
- Vite đã nâng lên 8.4.4; Node.js 20.18.0 cũ không đủ. Docker đã chọn Node 22; chạy native nên dùng Node 22 LTS >=22.12.

## 5. Đưa lên GitHub
Chỉ thực hiện khi bạn muốn đưa mã nguồn lên repo do bạn quản lý. Không push .env, .env.deploy, backup, PAT, Gemini key hoặc dữ liệu riêng tư. Nếu một secret đã từng commit thì .gitignore không xóa lịch sử; phải thu hồi/đổi secret bị lộ.
Kiểm tra git status, git check-ignore .env; review tất cả file staged trước khi commit. Workflow .github/workflows/ci-cd.yml chạy khi PR/push main hoặc master / workflow_dispatch. Mở GitHub > Actions > SpecGuardAI CI-CD.
Khi các gate pass và có quyền phát hành, tag v0.15.0 sẽ kích hoạt release lên GitHub Container Registry. Đây là continuous delivery image, không tự merge PR hoặc tự triển khai vào server production. Không cần GEMINI_API_KEY cho CI. Xem docs/15-testing-security-deployment/CI_CD.md.
## 6. Dừng hệ thống
```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml down
```
Không dùng `-v` trên dự án sẵn có. Chỉ CI disposable dùng down -v trong project specguardci.
## 7. Phạm vi xác nhận
Bản vá đã biên dịch toàn bộ nguồn Java, chạy 22 ca JUnit độc lập, 39 ca frontend, build frontend và npm audit. Docker/CI/integration/Trivy/live Gemini chưa được chạy ở máy tạo gói. Spring Boot 3.5.16 và RabbitMQ 3.13 là nhánh hết hỗ trợ OSS/community; bản demo local không được xem là đủ điều kiện internet production. Trước triển khai public cần nâng lên nhánh được hỗ trợ, scan sạch, TLS và test tích hợp đầy đủ.
