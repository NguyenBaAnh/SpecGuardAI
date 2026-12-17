# SpecGuard AI - Java Edition | Phase 12

**Version:** 0.12.0 • Web Application • React 18 + TypeScript + Vite

## 1. Tích hợp dự án

Giải nén `SpecGuardAI_Phase12.zip`, sao chép thư mục `SpecGuardAI` vào thư mục dự án chính đã có Phase 11. Giữ nguyên `backend/`, `docker-compose.yml`, `.env`, các migration và tài liệu cũ. Phase 12 không thay đổi source Backend hoặc database.

Cấu trúc sau khi ghép:

```text
SpecGuardAI/
  backend/                     # Phase 11
  frontend/                    # Phase 12
  docs/12-frontend/
  docker-compose.yml           # Phase 11
  docker-compose.frontend.yml  # Phase 12
  SETUP_ENV.ps1                # Phase 11
  START_BACKEND.bat            # Phase 11
  START_FRONTEND.bat           # Phase 12
  START_FULLSTACK.bat          # Phase 12
  .env                         # tạo local, không commit
```

## 2. Chạy trên Windows (khuyến nghị)

Yêu cầu: Docker Desktop đang chạy, Node.js 20 hoặc 22 LTS, npm, internet để tải Maven/npm packages và Docker images lần đầu.

1. Mở PowerShell tại thư mục `SpecGuardAI`.
2. Nếu chưa tạo `.env`, chạy `powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_ENV.ps1`. Chọn email Administrator và email được tạo project. `PROJECT_CREATOR_EMAILS` phải chứa email Lead sẽ đăng ký/đăng nhập. Không chia sẻ `.env`.
3. Khởi động Backend: `docker compose up -d --build`. Kiểm tra `docker compose ps` và `curl.exe http://localhost:8080/health`. Backend V11 cần được build/kiểm thử runtime thành công trước khi dùng UI.
4. Cài và chạy Frontend:

```powershell
cd frontend
npm install
npm run dev
```

Hoặc chạy `START_FRONTEND.bat` từ thư mục gốc. Truy cập **http://localhost:5173**. Không mở `index.html` trực tiếp vì source cần Vite.

Vite chuyển tiếp `/api` và `/health` sang `http://localhost:8080`. Không cần đưa JWT Secret, Gemini API key, database password hay GitHub token vào biến môi trường của Frontend.

**Lưu ý:** luôn dùng `localhost` cho UI, không đổi lẫn `127.0.0.1`, vì cookie và origin có thể khác nhau. Cấu hình V11 dành cho local dùng `SECURE_COOKIES=false`, `CORS_ORIGINS=http://localhost:5173`. Khi triển khai thật, dùng HTTPS, secure cookie và origin được phép.

## 3. Chạy toàn bộ bằng Docker (không cần Node local)

Sau khi tạo `.env`, chạy tại gốc:

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build
```

Hoặc chạy `START_FULLSTACK.bat`. Frontend được build bằng Node trong Docker, phục vụ bởi Nginx ở `http://localhost:5173`; Nginx proxy `/api/` đến `backend:8080`. Không chạy song song Vite và container Frontend trên cùng cổng.

Dừng stack:

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml down
```

Không dùng `down -v` nếu cần giữ dữ liệu PostgreSQL.

## 4. Quy trình thao tác mẫu

1. Đăng ký hoặc đăng nhập. Administrator dùng thông tin bootstrap V11; tài khoản Lead cần thuộc allowlist tạo project.
2. Mở Danh sách dự án → Tạo dự án → chọn dòng dự án → Mở dự án. Role được lấy từ danh sách thành viên thật của Backend, không có nút giả lập role.
3. Mở Kho mã → Kết nối GitHub. Dùng repo công khai hoặc token chỉ đọc đã được phép sử dụng. Chọn repo → Đồng bộ → Pull Requests.
4. Mở Danh sách đặc tả → Tạo đặc tả → chọn phiên bản → thêm Acceptance Criteria và Method Contract. Gửi duyệt và Lead phê duyệt. Với thao tác sửa, tải resource trước để lấy ETag. Các form có thể dùng UUID của resource hiện tại; chọn bản ghi trong bảng để điền ngữ cảnh tự động.
5. Mở PR Workspace → Đặc tả đã liên kết → Cập nhật liên kết spec. Điền mảng `specVersionIds` (UUID của các phiên bản APPROVED). PUT thay thế toàn bộ liên kết, nên tải danh sách hiện tại trước khi sửa.
6. Chọn Phân tích PR. Phiên bản V11 chỉ chấp nhận `RULE_BASED`. Theo dõi job hoặc mở Trạng thái job; khi hoàn thành mở Kết quả phân tích và Risk Assessment.
7. Xem Diff Viewer, AI Review, Specification Compliance và Test Laboratory. V11 chưa tạo test bằng LLM; danh sách rỗng là kết quả hợp lệ. Không giả lập nhận xét AI hoặc dữ liệu sản phẩm. Nếu Backend có test ứng viên, chọn test → chi tiết → chỉnh revision hoặc duyệt/từ chối. Để duyệt, cần xác nhận expected output, đúng revision, ETag và analysis CURRENT. Nếu `needsConfirmation=true`, sửa revision và xác minh từng bộ dữ liệu trước khi duyệt.
8. Mở Dashboard để xem số liệu từ Backend. Nhập JaCoCo XML và đúng commit SHA ở tab Nhập coverage. Không có báo cáo thì hiển thị N/A.

## 5. Build và test

```powershell
cd frontend
npm install
npm test
npm run build
npm run preview
```

`npm test` kiểm tra API client bằng Node test runner và TypeScript. `npm run build` kiểm tra kiểu dữ liệu và build Vite production. `npm run preview` phục vụ bundle đã build. Chỉ sử dụng một tiến trình Frontend trên port 5173. Không cần install thêm package test ngoài dependencies trong `package.json`.

## 6. Khắc phục lỗi

| Hiện tượng | Kiểm tra |
|---|---|
| npm EAI_AGAIN / ENOTFOUND | Internet/DNS/proxy đến npm registry. Chạy lại npm install sau khi kết nối được. |
| Backend không kết nối | Docker Desktop, docker compose ps, log Backend và health ở port 8080. |
| 401 | Đăng nhập lại, không mở UI bằng file://. Refresh cookie phải được Backend trả về hợp lệ. |
| 403 hoặc 404 | Role, membership, project creator allowlist hoặc tài nguyên sai project. |
| 409 | Đọc lại trạng thái spec, analysis hoặc test. V11 chỉ có RULE_BASED. |
| 412/428 | Tải lại tài nguyên và ETag mới trước khi gửi lại. |
| 429 | Rate limit Backend/GitHub; không gửi request liên tục. |
| Coverage N/A | Chưa có báo cáo JaCoCo đúng commit hoặc dữ liệu chưa có mẫu số. |
| Test trống | V11 chưa tạo test qua LLM. Phase 13 sẽ bổ sung AI Engine. |
| SMTP không gửi mail | Kiểm tra cấu hình SMTP của V11; không có token reset giả trên UI. |

## 7. Phạm vi nghiệm thu

Đã xây dựng 22 màn hình theo V10 và ánh xạ 83 operation theo V09/V11 (bao gồm 1 operation P1 bị khóa do Backend chưa hỗ trợ). Các màn hình dùng form theo schema, bảng kết quả, context navigation và view chuyên biệt cho diff, risk, test, dashboard; một số biểu mẫu dùng JSON cho dữ liệu phức tạp thay vì editor trực quan hoàn chỉnh.

Production source chỉ gọi API thật, không chứa fixture dùng làm dữ liệu nghiệp vụ. Gói này không chứa `node_modules`, binary build, `.env`, token hay dữ liệu thật. Môi trường phát triển bị giới hạn truy cập npm registry nên cần chạy `npm install`, `npm run build` và kiểm thử tích hợp trên máy người dùng. Xem `docs/12-frontend/VALIDATION_REPORT.md`.
