# Hồ sơ bàn giao Phase 16

- Runtime: giữ nguyên baseline Phase 15 (0.15.0).
- Báo cáo: SpecGuardAI_FINAL_REPORT.docx, 52 trang.
- Slide: SpecGuardAI_DEFENSE.pptx, 16 slide, có ghi chú thuyết trình.
- Truy vết: FINAL_TRACEABILITY.csv (45 yêu cầu chức năng); các tài liệu SRS, UC, API, UML, ERD lưu ở các phase tương ứng.
- Demo: mã Java + JUnit, spec, dữ liệu đầu vào, kịch bản PR và log kiểm chứng mẫu. Không tự push hoặc merge.
- Nguồn xác nhận JUnit integration: thông tin người dùng cung cấp (24 test, 0 failures, 0 errors, 0 skipped). Không thay thế bằng báo cáo CI giả. Các kết quả AI Gemini chưa thành công không được ghi là pass.
- Tương thích Windows: script RUN_TESTS_PHASE15.ps1 gọi npm.cmd và đặt múi giờ JVM UTC trong phiên chạy; evaluation dùng hotfix biên dịch qua tên tệp tương đối.
- Phase 01: phục dựng tóm tắt từ đề tài/phạm vi, không phải bản gốc.
- Không có .env thực, token, API key, dữ liệu database người dùng, dependency hoặc build cache.
- Kiểm tra lại pipeline/Docker tại máy chạy thực tế trước khi nộp, giữ nguyên .env và dữ liệu đang sử dụng.
