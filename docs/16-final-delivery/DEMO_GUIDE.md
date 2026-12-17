# KỊCH BẢN DEMO VÀ HƯỚNG DẪN CHẠY SẢN PHẨM
SpecGuardAI – Chủ đề 02 – 16/12/2026

## A. Chuẩn bị trước khi bảo vệ (30–45 phút)
- Dùng chính thư mục đang chạy ổn định của bạn, không tạo lại .env hoặc database nếu đã có tài khoản.
- Mở Docker Desktop, kiểm tra docker compose ps và health. Không mở cùng lúc Vite và frontend Docker trên cổng 5173.
- Đăng nhập Lead (tài khoản email nằm trong PROJECT_CREATOR_EMAILS) và Admin (tài khoản bootstrap đã cấu hình của bạn). Không dùng chung mật khẩu hay chiếu mật khẩu/API key lên màn hình.
- Nếu có Reviewer và Developer riêng, đăng ký hai tài khoản, cho Lead thêm vào project (vai trò REVIEWER, DEVELOPER tương ứng). Vai trò lấy từ backend, không phải menu giả.
- Chọn repository của nhóm, dùng public demo repo nếu nội dung không chứa bí mật. Nếu private, chỉ dùng PAT fine-grained đọc repository, contents, issues và pull requests theo quyền được cấp.
- Tạo hai branch demo ở mục B. Chuẩn bị PR mở trước khi vào bảo vệ, không cần merge.
- Chạy các bài kiểm thử thật, lưu ảnh terminal và báo cáo của bạn. Không lấy screenshot QA fixture làm bằng chứng AI thực tế.

## B. Tạo demo PR thật bằng repo Java mẫu
Từ thư mục SpecGuardAI chạy trong PowerShell:
    
    powershell -NoProfile -ExecutionPolicy Bypass -File .\demo\prepare-demo-repo.ps1
    cd demo\demo-work
    git branch
    git diff main...review/withdrawal-boundary

Script tạo một repo mới tại demo/demo-work, hai branch main và review/withdrawal-boundary, không gọi mạng, không đổi cấu hình Git global. Nếu thư mục đã tồn tại, chọn -Destination một thư mục mới thay vì xóa dữ liệu cũ.
    
Tạo repository rỗng trên GitHub do bạn quản lý, không khởi tạo README. Sau đó tự thay YOUR_USERNAME và YOUR_REPOSITORY:
    
    git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPOSITORY.git
    git push -u origin main
    git push -u origin review/withdrawal-boundary

Trên GitHub chọn Compare & pull request, base main, compare review/withdrawal-boundary; title "Change withdrawal condition". Mở PR nhưng không merge. Ghi lại owner, repository name và số PR. Nếu cần GitHub đăng nhập, dùng cách xác thực tài khoản GitHub của chính bạn; không cung cấp token trong chat hay commit.
    
PR này đổi duy nhất điều kiện amount > balance thành amount >= balance. Tất cả test có sẵn kiểm tra 60, 101 và 0, thiếu ca bằng số dư. Xem SPEC_AND_ORACLE.md và test-data.json.
    
## C. Chuẩn bị đặc tả
1. Lead đăng nhập tại http://localhost:5173. Vào Danh sách dự án, tạo "Withdrawal Demo", chọn và mở dự án.
2. Vào Kho mã, kết nối GitHub với owner/name ở B; token đọc tùy nhu cầu. Đồng bộ và kiểm tra PR.
3. Mở Đặc tả -> tạo "SPEC-WALLET", title "Withdrawal", content theo demo/SPEC_AND_ORACLE.md.
4. Chọn version DRAFT và thêm từng tiêu chí:
   - AC-01: With balance=100 and amount=100, remaining returns 0.
   - AC-02: With balance=100 and amount=60, remaining returns 40.
   - AC-03: Reject amount>balance, amount<=0 or balance<0 with IllegalArgumentException.
5. (Tùy chọn) Thêm method contract: signature demo.Withdrawal.remaining(int balance, int amount), pre/postcondition theo SPEC_AND_ORACLE.md. Chọn criterion IDs thực tế trong project, không lấy ID giả.
6. Gửi duyệt (submit), Lead approve. Mỗi thao tác sửa yêu cầu đọc resource trước để lấy ETag mới. Kiểm tra version APPROVED.
7. Vào Pull Requests, chọn đúng PR -> Workspace -> Đặc tả đã liên kết -> cập nhật specVersionIds với UUID của APPROVED version. PUT thay toàn bộ liên kết hiện tại.

## D. Kịch bản bảo vệ (10 phút)
| Thời gian | Người trình bày / thao tác | Giải thích / kết quả cần thấy |
|---|---|---|
| 00:00–01:00 | Slides 1–3 | Vì sao review diff cần spec; bốn vai trò, phạm vi |
| 01:00–02:30 | Slides 4–8 | Nghiệp vụ, SRS, architecture, Adapter, Strategy, ERD |
| 02:30–03:15 | Slides 9–11 | API bất đồng bộ và risk |
| 03:15–04:00 | Slide 12 | Oracle AC-01 và lỗi thay > thành >= |
| 04:00–04:45 | Live: Lead, mở spec APPROVED | Chỉ rõ AC-01 và việc bất biến phiên bản |
| 04:45–05:30 | Live: PR Diff | Chỉ đúng file Withdrawal.java, thay đổi > thành >=; spec đã link |
| 05:30–06:15 | Live: Analyze | Chọn RULE_BASED nếu không chắc Gemini. Nhận jobId và theo dõi job |
| 06:15–07:30 | Live: risk/review/compliance | Điểm, feature, nhãn; UNKNOWN nếu thiếu AI/bằng chứng. Reviewer quyết định nội bộ |
| 07:30–08:30 | Live: Test Lab (nếu có AI output thật) | Đọc input/expected/code, sửa và xác nhận revision; export test đã duyệt |
| 08:30–09:15 | Slides 13–14 | Accuracy 10% baseline; 24 Java, 39 FE; không bịa coverage |
| 09:15–10:00 | Slide 16 | Kết luận, giới hạn và hướng phát triển |

Nếu muốn trình diễn HYBRID/LLM_ONLY, thử trước bằng Admin SCR-21: cấu hình provider GEMINI, model có generateContent với key, quota/timeout thích hợp, enabled, promptVersion. Lưu configuration, xác nhận có config đang dùng, không chiếu secret. Chọn HYBRID trong PR Analyze. Nếu live provider không trả kết quả, không khẳng định AI đã sinh test. Dùng rule-based và oracle thủ công trên slide để giải thích thiết kế.

## E. Xác nhận test và review
- Mở Review hoặc Specification Compliance. Chọn nhận xét hoặc assessment thực tế, kiểm tra evidence với diff và AC-01.
- Reviewer/Lead lưu nhận xét hoặc quyết định CHANGES_REQUESTED nội bộ; không thao tác merge.
- Nếu Gemini có test candidate: chọn đúng revision, xem input (100,100), expected=0. Không duyệt khi needsConfirmation=true hoặc analysis stale. Sửa revision, xác nhận expected bằng spec, đọc lại record để có ETag mới, approve và export.
- Nếu không có candidate, màn hình rỗng là hợp lệ. Mở demo/test-data.json và SPEC_AND_ORACLE.md, mô tả test thủ công; không tự chèn dữ liệu giả vào backend.
- Muốn kiểm chứng oracle bên ngoài: ở repo demo, thêm phương thức test do người viết ở SPEC_AND_ORACLE.md vào WithdrawalTest.java và chạy mvn test. Base pass, head có lỗi biên fail. Chỉ chạy mã đã được đọc, xác minh. Không chạy code AI tùy tiện.
- Dashboard: nếu chưa có PR review hoặc coverage thì N/A có ý nghĩa, không thay bằng số 0 giả.

## F. Phương án dự phòng khi mất mạng
1. Trước buổi demo, sync repo và chạy rule-based để lưu snapshot và analysis; nếu đã có kết quả AI hợp lệ, giữ snapshot đó.
2. Mở stored PR và job hiện có khi mất internet. Các phần dữ liệu đã đồng bộ vẫn có thể xem từ DB.
3. Mở slide 12, demo/test-data.json và diff local để minh họa oracle. Ảnh QA fixture trong docs/12-frontend/previews chỉ là ảnh minh họa.
4. Chỉ trình bày kết quả Gemini thật nếu có thể đối chiếu job/model và dữ liệu đầu vào.

## G. Chuẩn bị bằng chứng nộp
- Ảnh docker compose ps/health, PR live trong UI, spec version APPROVED, kết quả analysis, test approval/export nếu thực sự chạy.
- backend/target/surefire-reports, backend/target/site/jacoco/index.html (không sửa tay coverage).
- Kết quả frontend test, build, audit; test-results/http-smoke.json nếu chạy smoke.
- GitHub Actions run link, scan artifact nếu đã chạy. Che secret và thông tin repo riêng tư.
- Khi nộp báo cáo: điền giảng viên, nhóm, MSSV, phân công thực tế và link repository của nhóm.
