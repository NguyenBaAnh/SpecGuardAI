# Phase 08 — Database Design

- DATABASE_DESIGN.docx: đặc tả chính.
- DATA_DICTIONARY.csv và RELATIONSHIPS.csv: từ điển và khóa ngoại.
- diagrams/: ERD tổng quan và theo module (DOT/PNG/SVG).
- sql/: câu lệnh mẫu cho transaction, dashboard, smoke test (chạy trên DB thử nghiệm).
- backend/src/main/resources/db/migration/: xem tại thư mục gốc SpecGuardAI/backend/src/main/resources/db/migration, V1–V4.

## Triển khai
PostgreSQL 16 trở lên, tạo DB rỗng, cấu hình Flyway trong Spring Boot. Không chạy migration lên DB có dữ liệu nếu chưa kiểm tra lịch sử phiên bản. Không dùng Hibernate ddl-auto=create/update; dùng validate. Các câu lệnh :param trong transaction/dashboard là mẫu cho NamedParameterJdbcTemplate, không chạy nguyên file bằng psql. Smoke test dùng psql và rollback; chưa chạy nếu môi trường không có PostgreSQL. Các sơ đồ theo module hiển thị cột chính; schema SQL và CSV là nguồn đầy đủ.
