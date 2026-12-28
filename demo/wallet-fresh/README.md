# WalletDemo trên bản cài mới

Ngày 29/12/2026 theo giờ Việt Nam. DEVELOPER nhập mã và chạy JUnit từ mã đã lưu. REVIEWER duyệt từng bản sau khi kiểm tra đề xuất của Gemini 3.1 Flash-Lite. LEAD mở lại báo cáo trong lịch sử.

Dữ liệu dùng chung là [WalletDemo.java](../WalletDemo.java) và [WalletDemo.zip](../WalletDemo.zip). Khi dán mã, dùng toàn bộ nội dung tệp Java.

| Đầu vào | Giờ chạy | PASS / tổng | Đề xuất AI | Báo cáo | Ảnh giao diện |
|---|---|---|---|---|---|
| Tệp .java | 01:15:42 | 3/3 | [Gemini](java/Gemini.json) | [JSON](java/JUnit.json) | [PNG](java/JUnit.png) |
| Tệp .zip | 01:15:27 | 3/3 | [Gemini](zip/Gemini.json) | [JSON](zip/JUnit.json) | [PNG](zip/JUnit.png) |
| Dán mã | 01:15:11 | 3/3 | [Gemini](paste/Gemini.json) | [JSON](paste/JUnit.json) | [PNG](paste/JUnit.png) |

Tổng cộng 9 lượt thực thi đạt, 0 thất bại, 0 lỗi khác. Ba cách nhập cùng kiểm tra ba tình huống với số dư 100. Rút 60 còn 40, rút 100 còn 0 và rút 101 phải ném IllegalArgumentException.

Mỗi file Gemini.json ghi lại dữ liệu và mã JUnit đọc từ giao diện. JUnit.json là báo cáo tải từ Test Laboratory. Đối chiếu trường position của từng dòng với chỉ số bắt đầu từ 0 trong danh sách đề xuất.

[Tải trọn bộ minh chứng](../../docs/16-final-delivery/2026/WalletDemo_Kiem_thu_3_cach.zip)
