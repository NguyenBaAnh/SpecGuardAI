# SpecGuardAI — Hồ sơ cuối kỳ (Phase 16)
Môn Thiết kế & Xây dựng phần mềm, Chủ đề 02. Java 21, Spring Boot 3.5.16; React/TypeScript; PostgreSQL 16; RabbitMQ; Gemini tùy chọn. Bản tổng hợp trên nền ứng dụng 0.15.0, không đổi version runtime.

## Bắt đầu
1. Clone hoặc giải nén vào thư mục riêng, ví dụ `C:/Projects/SpecGuardAI`. Xem [hướng dẫn cài đặt và tài khoản thử](docs/16-final-delivery/2026/SpecGuardAI_Cai_dat.pdf).
2. Mở Docker Desktop với Linux containers. Nếu máy đang chạy bản khác, dừng nhóm container cũ trước khi dùng lại các cổng 5173, 8080, 5433, 5672 và 15672. Giữ nguyên volume và tệp `.env` của bản cũ.
3. Mở CMD tại thư mục gốc. Nếu chưa có `.env`, chạy `powershell.exe -NoProfile -File .\SETUP_ENV.ps1` và nhập email quản trị. Sau đó mở `START_FULLSTACK.bat`. Lần đầu cần Internet để Docker tải thư viện. Đợi đến khi cửa sổ hiển thị địa chỉ giao diện.
4. Mở http://localhost:5173; backend health http://localhost:8080/health.
5. Đăng nhập ADMIN bằng email và mật khẩu ban đầu trong `.env`. Ba tài khoản dự án trong hướng dẫn cần đăng ký qua giao diện. Để thử mà chưa có khóa Gemini, tạo dự án rồi chọn Kho mã → Nhập mã trực tiếp → chọn `demo/WalletDemo.java` → Xem trước.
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
