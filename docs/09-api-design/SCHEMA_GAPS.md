# Schema alignment register

## GAP-01 — Quyền tạo project
- Hiện trạng: SRS yêu cầu quyền tạo riêng; users chỉ có USER/ADMIN, role theo project.
- Hướng xử lý: Bổ sung project_creator_grants hoặc cấu hình allowlist được kiểm soát; không tự cấp khi đăng ký.

## GAP-02 — Risk policy
- Hiện trạng: risk_policies chưa có danh sách module quan trọng.
- Hướng xử lý: Bổ sung bảng risk_policy_modules (policy_id, path_pattern) hoặc JSONB bất biến.

## GAP-03 — AI review và test metadata
- Hiện trạng: review_findings chưa có category, suggestion; test_revisions chưa có technique, steps, objective; analysis_results chưa có test-gap có cấu trúc.
- Hướng xử lý: Bổ sung cột/bảng phiên bản hóa; API hiện biểu diễn phần có thể lưu, chưa nghiệm thu toàn bộ FR-26/28/30.

## GAP-04 — Impact labels P1
- Hiện trạng: Không có bảng lưu label và xác nhận.
- Hướng xử lý: Không bật endpoint P1 trong MVP; bổ sung persistence và endpoint xác nhận khi triển khai P1.

## GAP-05 — Lịch sử commit và lý do trả spec
- Hiện trạng: pr_events chưa có SHA commit chi tiết; audit_entries chưa có trường lý do.
- Hướng xử lý: Bổ sung pr_commits và audit detail được lọc bí mật; không giả lập dữ liệu.

## GAP-06 — Bí mật và quota
- Hiện trạng: credential_ref/secret_ref chỉ là tham chiếu; chưa có secret store hoặc bộ đếm quota.
- Hướng xử lý: Triển khai kho bí mật ngoài DB, bộ đếm quota atomic và chính sách cho phép gửi source; kiểm thử trước tích hợp.

## GAP-07 — Freshness và ETag
- Hiện trạng: Schema có version trên một số aggregate; trigger/service phải tăng version khi child thay đổi.
- Hướng xử lý: Đảm bảo transaction khóa parent và tăng version; kiểm thử race giữa sync, relink, accept, export.

## GAP-08 — CSRF và mật khẩu
- Hiện trạng: Refresh cookie cần token CSRF; email reset cần dịch vụ gửi thư.
- Hướng xử lý: Cấu hình cookie và mail service; không ghi token vào log; kiểm thử luồng browser.