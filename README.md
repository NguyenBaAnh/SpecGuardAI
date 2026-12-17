# SpecGuardAI — Hồ sơ cuối kỳ (Phase 16)
Môn Thiết kế & Xây dựng phần mềm, Chủ đề 02. Java 21, Spring Boot 3.5.16; React/TypeScript; PostgreSQL 16; RabbitMQ; Gemini tùy chọn. Bản tổng hợp trên nền ứng dụng 0.15.0, không đổi version runtime.

## Bắt đầu
1. Giải nén vào thư mục không dấu (ví dụ C:/Projects/SpecGuardAI). Nếu đã có bản chạy ổn định: sao lưu, chỉ lấy tài liệu mới, các script đã sửa và thư mục demo; không thay .env/kho dữ liệu.
2. Mở Docker Desktop. Nếu cài mới: powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_ENV.ps1.
3. Double-click START_PHASE15.bat hoặc chạy Docker Compose theo README_PHASE15.md.
4. Mở http://localhost:5173; backend health http://localhost:8080/health.
5. Kiểm thử: powershell -NoProfile -ExecutionPolicy Bypass -File .\RUN_TESTS_PHASE15.ps1 (JDK 21, Maven 3.9+, Node 22.12+, Python 3.11+, Docker). Script dùng npm.cmd và tạm thiết lập UTC khi Maven chạy.
6. Phase 14: cd evaluation; python evaluate.py (không cần key). Gemini tùy chọn, đừng ghi key vào mã nguồn.

## Bàn giao
- backend/, frontend/: mã nguồn, unit/integration tests, lockfiles, Flyway.
- evaluation/: 300 ca tổng hợp, evaluator và kết quả baseline đã lưu.
- docs/01–15: tài liệu thiết kế và kiểm thử theo các bước.
- docs/16-final-delivery/: báo cáo cuối kỳ, ma trận truy vết, slide và hướng dẫn.
- demo/: ví dụ Java có PR hồi quy, dữ liệu/expected và script tạo repo demo cục bộ.
- .github/workflows/: CI/CD; Docker Compose các cấu hình.
Không đóng gói .env, database thực, token, node_modules, target hay backup. Không tự merge, không tự execute AI code; không đưa lên Internet production khi chưa hoàn thành hardening và xác minh.

## Trạng thái bằng chứng
Người học xác nhận đã chạy thành công tất cả bài kiểm thử bước 15. Log đã cung cấp: 24 JUnit, 0 lỗi/0 thất bại/0 bỏ qua, integration executed=True. Chưa nhận artifact JaCoCo, log CI/Trivy hoặc kết quả Gemini thành công; không gán số liệu không có chứng cứ. Baseline AI: 240 ca test, accuracy 10%, macro-F1 0.05; đánh giá tổng hợp thử nghiệm.
