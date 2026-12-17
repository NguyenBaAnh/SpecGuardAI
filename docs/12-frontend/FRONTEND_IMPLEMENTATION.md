# SGA-FE-001 - Frontend Implementation
Version 0.12.0 · Phase 12

## Căn cứ thiết kế
- V09: OPENAPI.yaml (83 operation, 89 schema). `frontend/src/contract.json` được trích xuất từ hợp đồng, giữ method, path, request, response, parameter, x-role, API ID, priority.
- V10: SCREEN_API_MATRIX.csv (22 màn hình) và DESIGN_TOKENS.json.
- V11: API_IMPLEMENTATION_MATRIX.csv, SecurityConfig, IdentityService, GitService, AnalysisService, SpecificationService, ReviewService. Trạng thái chưa triển khai của API được giữ rõ ràng.

## Kiến trúc Frontend
`index.html` → `main.tsx` (App, workspace state, role guard, schema forms, results) → `api.ts` (contract, serialization, validation, session lifecycle, request) → `/api/v1` (Vite/Nginx proxy) → Backend Spring Boot. `styles.css` tái sử dụng màu V10. Backend là nguồn xác thực quyền và dữ liệu duy nhất.

```mermaid
flowchart LR
 A[React App] --> B[Workspace state and screens]
 B --> C[Schema-based operation forms]
 B --> D[Specialized result views]
 C --> E[API Client]
 D --> E
 E --> F[Same-origin proxy]
 F --> G[Spring Boot V11]
```

## Hợp đồng và trạng thái
- Access token chỉ tồn tại trong bộ nhớ. Refresh cookie HttpOnly do Backend cấp; gửi CSRF từ `sg_csrf` ở refresh/logout. Không lưu JWT vào localStorage/sessionStorage.
- Refresh single-flight; chỉ tự retry GET sau 401. Mutation cần người dùng kiểm tra rồi gửi lại. Response phiên cũ bị loại bỏ sau logout/login lại.
- RBAC: role theo từng project lấy từ `listMembers`; Admin không mặc nhiên có quyền đọc mã nguồn. Project creator allowlist được Backend xác minh.
- Context IDs được điền từ bản ghi người dùng chọn. ETag cache theo resource; nếu mismatch cần tải lại tài nguyên. Backend xác minh cross-project và stale.
- Job polling mỗi 3 giây, tối đa 120 lần; dừng khi COMPLETED/FAILED, đổi project/PR, logout hoặc unmount. Không tự submit job mới khi timeout.
- PR update/spec links thay đổi làm xóa context analysis hiện hành. Chặn duyệt và export nếu chưa biết freshness CURRENT. Backend vẫn kiểm tra freshness tại transaction.
- Test revision và expected output: trạng thái, revision, dữ liệu kiểm thử, mã JUnit chỉ hiển thị/chỉnh sửa. Không thực thi mã trong browser.
- Diff: render text an toàn, số dòng BASE/HEAD lấy từ unified hunk. Không dùng `dangerouslySetInnerHTML`.
- Coverage: upload multipart JaCoCo, max 5 MB; không đo coverage bằng LLM. `N/A` nếu không có dữ liệu.

## Điểm nối Phase 13
- Nâng cấp lựa chọn `requestAnalysis` sau khi LLM_ONLY/HYBRID thực sự hỗ trợ; đồng bộ API status và OpenAPI.
- Kết quả AI finding, compliance, JUnit candidate dùng endpoint hiện có. Không tự động merge/chạy mã.
- Hoàn thiện editor trực quan cho test data/JML và chọn đa spec bằng danh sách thay vì nhập JSON; giữ khả năng nhập liệu nâng cao.

## Thiết kế điều hướng
Các màn hình SCR-01..SCR-04 quản lý identity; SCR-05..SCR-10 và SCR-19 quản lý dự án/spec/repository; SCR-11..SCR-17 là PR Workspace; SCR-18 thống kê; SCR-20..SCR-22 admin/audit. Sau đăng nhập, chọn project, rồi repository, spec hoặc PR. Chọn hàng từ bảng để truyền context qua màn hình. Hệ thống dùng hash route ở client; khi refresh trang cần chọn lại workspace để tránh lưu nhầm ID của phiên trước. Reset password hỗ trợ `/reset-password?token=...`.

## Mô hình các view
| View | Hiện thực |
|---|---|
| Authentication | Form login/register/reset, profile, password change |
| Project | List, create, detail, membership, policy |
| Specification | List/spec versions, criteria, method contract, issue links, submit/approve/return/archive |
| Git | Repo list/connect/sync, PR list, snapshots, diff, review, history |
| Analysis | Rule-based job, polling, history, risk features, compliance, finding |
| Test | Candidate, revision, JSON test data, human confirmation, export ZIP |
| Dashboard | KPI, risk distribution, coverage trend/import |
| Admin | Account state/role, AI configuration, audit |

Ma trận chi tiết: `FRONTEND_TRACEABILITY.csv`. Bản Phase 12 không tự ý cập nhật migration/Backend V11. 83 operation ánh xạ giao diện không đồng nghĩa 83 endpoint đã qua integration test.
