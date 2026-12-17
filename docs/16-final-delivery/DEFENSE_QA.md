# CÂU HỎI PHẢN BIỆN THAM KHẢO
1. Vì sao chọn Java? Java phù hợp trọng tâm đặc tả phương thức, kiểu dữ liệu và JUnit 5; Spring Boot giúp tách controller/service/domain và Spring Security hỗ trợ bảo mật.
2. Khác công cụ review thông thường? Hệ thống thêm version đặc tả và AC liên kết snapshot, quyết định người dùng được lưu tách khỏi gợi ý AI.
3. Tại sao PR phải gắn bản spec đã duyệt? Cố định tiêu chí nghiệm thu; nếu thay đổi bản nháp thì không được làm biến đổi kết quả trước đó.
4. Hash SHA dùng làm gì? Nhận diện snapshot; khi head SHA đổi phải phân tích lại, tránh duyệt test dựa trên mã cũ.
5. Vì sao chọn kiến trúc phân lớp thay vì microservices? Quy mô nhóm nhỏ, giảm chi phí triển khai; queue vẫn tách công việc dài. Khi mở rộng có thể tách module.
6. Adapter nằm ở đâu? GitProvider và GitHubAdapter, GitService phụ thuộc interface. GitLab là mở rộng, chưa hoàn thành.
7. Strategy nằm ở đâu? RiskStrategy và RuleBasedRiskStrategy; hybrid/LLM-only chọn feature và weights phía worker. Có thể tách implementation riêng để tăng OCP.
8. Tại sao dùng RabbitMQ và Outbox? HTTP trả nhanh 202; transaction lưu job và outbox, publisher gửi message sau; lease và idempotency kiểm soát ghi trùng.
9. Nếu worker crash? Cơ chế recover và retry; PostgreSQL lưu trạng thái. Chưa chứng minh exactly-once cho mọi sự cố.
10. Risk điểm 60 ý nghĩa gì? Theo ngưỡng policy tại phiên bản đó; không là xác suất 60% lỗi. Thiếu feature loại khỏi mẫu số.
11. Test gap có phải coverage? Không. Thấy source đổi mà test không đổi chỉ là heuristic. Coverage cần JaCoCo XML theo commit.
12. AI có thể bịa evidence không? Có. Hệ thống kiểm tra định dạng/path/line/criterion, dùng UNKNOWN nếu thiếu bằng chứng; reviewer vẫn phải xác minh ngữ nghĩa.
13. Vì sao không tự chạy test? AI có thể sinh code không tin cậy, expected sai hoặc tác động môi trường. Test chỉ lưu dạng text, xuất sau phê duyệt.
14. Vì sao accuracy baseline thấp? Các mẫu thay đổi nhỏ có rủi ro nghiệp vụ nhưng size/criticality/testGap không phân biệt tốt, đa số bị dự đoán LOW. Dataset tổng hợp chưa đại diện PR thật.
15. Hybrid tốt hơn chưa? Chưa có kết quả hợp lệ để kết luận. Phải chạy cùng tập test, báo số ca hợp lệ và đánh giá định tính.
16. Làm sao đánh giá test sinh ra? So với AC/oracle, kiểm tra syntactic validity và compilation/execution chỉ trong sandbox kiểm soát con người, đo tỉ lệ bắt lỗi, chất lượng assertion và mức sửa thủ công. Hiện chưa chạy code AI tự động.
17. Vì sao dùng ETag? Optimistic concurrency để không ghi đè version đã bị thay đổi. Client tải lại record khi 412/428.
18. Admin có xem mọi PR không? Không mặc định. RBAC theo project; quyền admin hệ thống khác membership.
19. API key được lưu ở đâu? Secret được mã hóa qua SecretStore/Crypto, key ngoài DB; không phản hồi secret cho UI.
20. NPM audit 0 nghĩa là không có lỗ hổng? Không, đó là kết quả scan dependency thời điểm chạy. Còn image scan, cấu hình, quyền, runtime.
21. Docker Compose có tự deploy internet? Không. Local bind loopback; workflow CD publish image khi gate pass. Production cần TLS, dependency hỗ trợ, backup/restore và scan.
22. Số liệu coverage của đồ án bao nhiêu? Chưa có artifact JaCoCo được gửi để công bố. Mở báo cáo thực tế ở backend/target/site/jacoco/index.html.
23. Khi mất Gemini có demo được không? Rule-based chạy không cần key, vẫn xem risk/snapshot; không sinh test LLM giả. Trình bày oracle do người viết.
24. Khi PR mới commit sau approve thì sao? Kết quả stale, không dùng để duyệt phiên bản mới. Đồng bộ và phân tích lại.
25. Cải tiến quan trọng nhất? Dataset PR thật có nhãn độc lập, AST Java, policy hiệu chỉnh tách development/test, đo hiệu quả reviewer thực tế.
