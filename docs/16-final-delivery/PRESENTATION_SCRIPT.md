# GỢI Ý LỜI THUYẾT TRÌNH THEO SLIDE
Thời lượng: 7–10 phút thuyết trình và demo linh hoạt. Sử dụng lời nói tự nhiên, không đọc nguyên văn.

1. **Giới thiệu.** Em xin trình bày đồ án SpecGuardAI. Mục tiêu của nhóm là hỗ trợ review một Pull Request dựa cả vào diff và yêu cầu nghiệp vụ, để reviewer biết nên tập trung vào đâu và có thêm phương án kiểm thử.
2. **Bài toán.** Khi PR có nhiều thay đổi, đọc diff thủ công tốn công. Build pass không đồng nghĩa đáp ứng đặc tả: nếu test không chứa ca biên, lỗi vẫn có thể tồn tại. Chúng em tạo một luồng có spec version, snapshot và phần kiểm tra người dùng.
3. **Phạm vi.** Có bốn vai trò chính. Developer tạo đặc tả, phân tích PR và sửa test; Reviewer xem bằng chứng, Lead quản lý dự án và phê duyệt spec; Admin quản trị hệ thống. Giới hạn GitHub chỉ đọc và Java/JUnit 5 giúp đồ án khả thi.
4. **Nghiệp vụ.** Đặc tả được duyệt trước, gắn với PR. Hệ thống ghi SHA, tạo job, phân tích; người dùng kiểm tra rồi quyết định. Merge vẫn nằm ở GitHub.
5. **SRS và truy vết.** Ví dụ FR-14 yêu cầu PR chỉ gắn với spec đã duyệt cùng project. UC-07 mô tả luồng, API nhận specVersionIds, frontend có form workspace, backend phải từ chối link khác project. Đó là cách nối yêu cầu đến test.
6. **Kiến trúc.** React gửi REST tới Spring Boot. Application điều phối; Domain giữ thuật toán; Infrastructure JDBC và adapter GitHub. RabbitMQ tách phân tích khỏi luồng HTTP, PostgreSQL giữ trạng thái.
7. **OOD.** Adapter tách GitService khỏi GitHub; Strategy chuẩn hóa risk theo trọng số; Outbox lưu sự kiện cùng job. Coupling còn ở DB và nhánh chiến lược; đây là hướng có thể cải tiến.
8. **Dữ liệu.** Spec version, PR snapshot và policy gắn vào job. Nhờ vậy kết quả không bị dùng nhầm cho commit mới; stale chặn duyệt/xuất. Migration V1–V6 là schema mới nhất.
9. **Giao diện/API.** Demo có 22 màn hình và contract 83 operation, một operation P1 chưa hỗ trợ. Khi gọi phân tích, server phản hồi 202 và job ID để UI theo dõi.
10. **AI.** Gemini được gọi với diff và tiêu chí đã liên kết. Đầu ra JSON bị kiểm tra, AC thiếu bằng chứng UNKNOWN; ứng viên test PENDING và cần con người xác nhận.
11. **Risk.** Điểm dùng trọng số của feature khả dụng; không có LLM thì không đưa trọng số LLM vào mẫu số. Điểm là heuristic chứ không phải xác suất lỗi.
12. **Ví dụ.** Đổi > thành >= làm rút hết số dư bị sai. Spec AC-01 nói rõ 100 trừ 100 phải bằng 0. Ca JUnit assertEquals(0, ...) bắt được lỗi mà test cũ không kiểm tra. Đây là oracle mẫu do người viết.
13. **Đánh giá.** 300 ca tổng hợp, 240 test. Rule-based chỉ đạt 10% accuracy, macro F1 0,05; không đủ tốt để thay reviewer. Chưa có kết quả Gemini hợp lệ để so sánh, cho nên không khẳng định Hybrid vượt trội. Cần bổ sung PR thật, nhãn độc lập.
14. **Kiểm thử.** Log Windows xác nhận 24 JUnit không lỗi/skip, frontend suite trước đó 39/39, static 10/10. Có Docker/CI/CD và kiểm soát quyền, secret; chưa công bố tỷ lệ coverage khi chưa có báo cáo JaCoCo.
15. **Demo.** Mở spec APPROVED, PR diff, tạo job, xem risk và compliance. Nếu có test candidate thật thì kiểm tra revision, expected rồi duyệt/export. Nếu Gemini lỗi, chạy rule-based và giải thích oracle đã chuẩn bị.
16. **Kết luận.** Nhóm đã triển khai chuỗi từ yêu cầu đến PR và kiểm thử. Điểm mạnh là truy vết, cơ chế duyệt và kiến trúc; hạn chế là đánh giá AI và môi trường production. Cảm ơn thầy/cô và các bạn.
