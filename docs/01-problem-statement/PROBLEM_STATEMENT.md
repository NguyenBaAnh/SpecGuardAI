# Khảo sát bài toán — tổng hợp theo đề bài và Phase 02
Review PR bằng tay tốn công khi tốc độ thay đổi cao. Reviewer phải đọc diff, truy ngược spec, nhận diện rủi ro và kiểm tra thiếu test. Coding agent tạo nhiều thay đổi nhưng chưa bảo đảm ngữ nghĩa phù hợp yêu cầu.
Mục tiêu: đồng bộ PR chỉ đọc, liên kết tiêu chí chấp nhận, tóm tắt/rủi ro/nhận xét và ứng viên JUnit 5; người có quyền quyết định.
Phương án đối chiếu: GitHub pull request review hỗ trợ diff, thảo luận, lịch sử; static analysis phát hiện mẫu lỗi theo luật; LLM hỗ trợ giải thích ngữ nghĩa nhưng cần xác minh. SpecGuardAI kết hợp spec version, PR snapshot, policy rủi ro và phê duyệt con người.
Phạm vi Java/JUnit 5, GitHub, web; GitLab và tự merge/tự chạy test ngoài MVP.
Nguồn: đề bài Chủ đề 02, PROJECT_SCOPE.docx, SRS.docx. Đây là bản tổng hợp tái lập, không phải nguyên văn tài liệu 01 đã xuất trước đó.
