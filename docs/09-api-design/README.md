# Phase 09 — API Specification

- API_SPECIFICATION.docx: tài liệu thiết kế.
- OPENAPI.yaml: hợp đồng OpenAPI 3.1, mở bằng Swagger Editor hỗ trợ 3.1.
- POSTMAN_COLLECTION.json: import vào Postman; cấu hình baseUrl, token, ID, ETag, CSRF và file XML. Chạy từng request sau khi backend có sẵn, không chạy toàn bộ như E2E.
- API_TRACEABILITY.csv: ánh xạ API–FR–UC–DB.
- API_TEST_PLAN.csv: kịch bản kiểm thử chưa chạy.
- SCHEMA_GAPS.md: chênh lệch với migration phase 08; cần xử lý trước nghiệm thu.
- EXAMPLES.json: payload minh họa đã kiểm tra JSON Schema.

Không có server, credential thật hay dữ liệu thực nghiệm. Không thay đổi migration V1–V4. Endpoint P1 không bật trong MVP. API dùng UUID, JSON camelCase, UTC, bearer access token, refresh cookie.
