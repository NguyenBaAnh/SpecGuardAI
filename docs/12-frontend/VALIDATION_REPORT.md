# Validation Report — Phase 12

## Kết quả đã xác minh

| Kiểm tra | Kết quả |
|---|---|
| OpenAPI mapping | 83 operation, 22 màn hình, 89 schema; khớp dữ liệu trích từ V09/V10 |
| API client / contract TypeScript strict standalone | PASS |
| TypeScript/TSX transpilation (3 source/config files) | PASS |
| Node test runner | 35/35 PASS, xem API_CLIENT_TEST_RESULT.txt |
| Chromium test với phản hồi API fixture | Login, load projects, membership LEAD, repo → PR, diff BASE/HEAD, risk, human test confirmation + ETag, stale export guard, dashboard N/A đều PASS |
| Responsive spot check | Chiều rộng 390px không tràn ngang document trong màn hình Dashboard |
| Logout / runtime errors | PASS trong lượt QA trước; lượt cuối bị giới hạn thời gian sau responsive check |
| npm registry | EAI_AGAIN, không tải được dependencies |
| Full `npm run build` | CHƯA PASS: thiếu React/Vite và type definitions trong môi trường này |
| Live Spring Boot/PostgreSQL/RabbitMQ/GitHub | CHƯA KIỂM THỬ |
| 83 endpoint E2E | CHƯA KIỂM THỬ TOÀN BỘ |

Browser QA sử dụng React 18.2.0 có sẵn trong môi trường, transpile source TSX và fixture fetch riêng để kiểm tra UI. Đây không phải bundle Vite production của React 18.3.1 đã pin trong package.json. Fixture chỉ được sử dụng ở môi trường QA, không nằm trong source chạy chính thức. Ảnh trong `previews/` là ảnh chụp giao diện với dữ liệu QA minh họa, không phải dữ liệu GitHub thật hay kết quả AI thực nghiệm. Phiên bản chính thức cần được build và chạy cùng Backend V11 trên Windows/Docker.

## Điều kiện trước khi nghiệm thu
1. `npm install` và `npm run build` thành công khi có mạng.
2. Backend V11 chạy health check thành công, Flyway V1–V5 thực thi trên PostgreSQL.
3. Chạy quy trình trong FRONTEND_TEST_PLAN.csv bằng tài khoản Developer, Reviewer, Lead, Admin thật; đối chiếu 83 operation.
4. Kiểm tra SMTP, GitHub read-only, outbox/worker, coverage, JWT cookie/CSRF, ETag, khả năng phục hồi lỗi.
5. Kiểm tra accessibility, keyboard navigation và responsive trên thiết bị mục tiêu. Các chức năng AI LLM, sinh test và Impact Labels thuộc phase sau, không ghi nhận là đã hoàn thành.

## Quyết định triển khai
- React/Vite với CSS custom theo token V10, không thêm Tailwind dependency để giảm bề mặt cấu hình.
- Dùng form theo OpenAPI schema và context navigation dùng chung thay cho 22 editor chuyên biệt; các trường phức tạp (weights, criterionIds, test data) dùng JSON.
- Không sửa source Backend/migration. Docker Compose overlay là tùy chọn.
- Package.json pin phiên bản direct dependencies; chưa sinh lockfile do không thể truy cập npm registry. Cần commit package-lock.json sau lần npm install thành công.
