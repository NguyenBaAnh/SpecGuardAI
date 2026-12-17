# Checklist trước khi nộp
- [ ] Điền tên sinh viên, MSSV, nhóm, lớp, giảng viên, phân công thật trong báo cáo và slide.
- [ ] Điền link GitHub do nhóm sở hữu; review file staged, tuyệt đối không có .env/PAT/Gemini key/backup.
- [ ] Chạy stack và health thành công; chụp ảnh UI thật (che secret).
- [ ] Lưu surefire-reports và JaCoCo; frontend test/build/audit.
- [ ] Chạy smoke, GitHub Actions, image scan nếu quy định yêu cầu; chỉ báo kết quả có log.
- [ ] Chạy demo repo, kiểm tra spec, PR snapshot, analysis state, human decisions; export nếu có candidate thật.
- [ ] Nếu đánh giá Gemini mới thành công, lưu metrics.json/predictions.csv riêng và cập nhật báo cáo/slide nhất quán.
- [ ] Luyện demo không mạng dựa vào snapshot đã lưu và dữ liệu mẫu, không giả lập kết quả AI.
- [ ] Giữ database và .env của bản đang chạy, không chạy down -v, không ghi đè khóa mã hóa.
