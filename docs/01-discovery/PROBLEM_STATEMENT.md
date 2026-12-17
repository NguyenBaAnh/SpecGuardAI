\# SOFTWARE PROJECT – PROBLEM STATEMENT



\*\*Project:\*\* SpecGuard AI – Java Edition  

\*\*Project ID:\*\* SGA-02  

\*\*Document ID:\*\* SGA-PS-001   

\*\*Course:\*\* Thiết kế \& Xây dựng phần mềm  

\*\*Institution:\*\* Đại học Bách khoa Hà Nội



\## 1. Problem Background – Bối cảnh



Trong quy trình phát triển phần mềm hiện đại, Pull Request được sử dụng để quản lý, đánh giá và kiểm soát các thay đổi mã nguồn trước khi hợp nhất vào nhánh chính.



Khi số lượng thay đổi tăng lên, hoạt động review thủ công có thể tiêu tốn nhiều thời gian, phụ thuộc vào kinh nghiệm của reviewer và tiềm ẩn nguy cơ bỏ sót lỗi nghiệp vụ, lỗi hồi quy hoặc các trường hợp kiểm thử quan trọng.



Việc sử dụng các công cụ lập trình hỗ trợ AI và Coding Agent đặt ra nhu cầu nâng cao khả năng kiểm chứng mã nguồn dựa trên đặc tả phần mềm.



\## 2. Core Problem – Vấn đề cốt lõi



Quá trình review Pull Request hiện tại có thể gặp khó khăn trong việc liên kết thay đổi mã nguồn với yêu cầu nghiệp vụ, hợp đồng phương thức và tiêu chí chấp nhận.



Reviewer phải tổng hợp nhiều nguồn thông tin để đánh giá tính đúng đắn của thay đổi, trong khi Developer cần xác định các trường hợp kiểm thử và dữ liệu kiểm thử tương ứng.



Việc thiếu cơ chế hỗ trợ tập trung cho những hoạt động này có thể làm tăng thời gian review và nguy cơ bỏ sót các lỗi trước khi hợp nhất mã nguồn.



\## 3. Affected Stakeholders – Đối tượng liên quan



\- Developer: cần phát hiện lỗi sớm và bổ sung test phù hợp.

\- Reviewer: cần hiểu thay đổi, nhận diện rủi ro và đối chiếu đặc tả.

\- Tech Lead: cần kiểm soát chất lượng và theo dõi quy trình review.

\- Administrator: cần quản lý người dùng, quyền hạn và hoạt động hệ thống.



\## 4. Proposed Solution – Giải pháp đề xuất



Xây dựng SpecGuard AI, một hệ thống phần mềm sử dụng Java, kết hợp phân tích thay đổi mã nguồn, phân tích tĩnh và mô hình ngôn ngữ lớn để hỗ trợ review Pull Request dựa trên đặc tả.



Hệ thống cho phép quản lý dự án, quản lý người dùng, liên kết đặc tả với issue và Pull Request, thu thập diff từ repository, đánh giá rủi ro và sinh các đề xuất kiểm thử.



Kết quả phân tích phải có khả năng truy vết đến phiên bản mã nguồn, phiên bản đặc tả và các tiêu chí chấp nhận liên quan.



Hệ thống hỗ trợ sinh test case, dữ liệu kiểm thử và mã kiểm thử Java sử dụng JUnit 5. Các đề xuất phải được con người xem xét trước khi tích hợp vào bộ kiểm thử chính thức.



\## 5. System Objectives – Mục tiêu



\- Tập trung quản lý thông tin Pull Request và đặc tả phần mềm.

\- Tóm tắt nội dung thay đổi mã nguồn.

\- Phân loại mức độ rủi ro của Pull Request.

\- Phát hiện các dấu hiệu vi phạm tiêu chí chấp nhận.

\- Đề xuất nhận xét review có bằng chứng.

\- Sinh test case, test data và mã JUnit.

\- Hỗ trợ xác nhận và chỉnh sửa kết quả AI.

\- Cung cấp báo cáo về chất lượng kiểm thử và hiệu quả review.

\- Bảo đảm khả năng truy vết và mở rộng hệ thống.



\## 6. Constraints – Ràng buộc



\- Hệ thống chỉ truy cập repository ở chế độ đọc.

\- Không tự động merge Pull Request.

\- Không tự động chỉnh sửa mã nguồn repository.

\- Không thực thi tùy ý mã kiểm thử do AI sinh.

\- Phạm vi sinh test giới hạn ở Java và JUnit 5.

\- Kết quả AI mang tính đề xuất, không phải bằng chứng kiểm chứng hình thức.

\- Dữ liệu mã nguồn phải được xử lý theo quyền truy cập và chính sách bảo mật của dự án.

\- Kết quả phân tích phải gắn với phiên bản PR và đặc tả cụ thể.



\## 7. Input – Dữ liệu đầu vào



\- Pull Request metadata.

\- Source code diff.

\- Source code context.

\- Software specifications.

\- Acceptance criteria.

\- Java method contracts.

\- Git commit information.

\- Báo cáo kiểm thử và coverage nếu có.



\## 8. Output – Dữ liệu đầu ra



\- Pull Request summary.

\- Risk score và risk classification.

\- Review findings kèm bằng chứng.

\- Specification compliance report.

\- Candidate test cases.

\- Structured test data.

\- Generated JUnit test code.

\- Requirement traceability matrix.

\- Dashboard và báo cáo thống kê.



\## 9. Expected Benefits – Lợi ích kỳ vọng



SpecGuard AI được kỳ vọng giúp giảm công sức review thủ công, cải thiện khả năng phát hiện các lỗi vi phạm đặc tả, hỗ trợ xây dựng bộ kiểm thử phù hợp và nâng cao khả năng truy vết trong quy trình phát triển phần mềm.



Những lợi ích này sẽ được đánh giá thông qua dữ liệu thực nghiệm và phản hồi từ người dùng.



\## 10. Success Criteria – Tiêu chí thành công



\- Đồng bộ được Pull Request từ repository thực tế.

\- Phân tích được thay đổi mã nguồn Java.

\- Đối chiếu được thay đổi với đặc tả và tiêu chí chấp nhận.

\- Sinh được các đề xuất review, test case và test data.

\- Hỗ trợ xác nhận hoặc chỉnh sửa kết quả AI.

\- Bảo đảm quyền truy cập repository ở chế độ chỉ đọc.

\- Cung cấp được kết quả đánh giá AI trên bộ dữ liệu có nhãn.

\- Có khả năng cài đặt, triển khai và trình diễn quy trình nghiệp vụ hoàn chỉnh.

