# SpecGuard AI - Java Edition | Phase 12

**Version:** 0.12.0 • Web Application • React 18 + TypeScript + Vite

## 1. Tích hợp dự án

Giải nén `SpecGuardAI_Phase12.zip`, sao chép thư mục `SpecGuardAI` vào thư mục dự án chính đã có Phase 11. Giữ nguyên `backend/`, `docker-compose.yml`, `.env`, các migration và tài liệu cũ. Phase 12 không thay đổi source Backend hoặc database.

Cấu trúc sau khi ghép:

```text
SpecGuardAI/
  backend/                     # Phase 11
  frontend/                    # Phase 12
  docs/12-frontend/
  docker-compose.yml           # Phase 11
  docker-compose.frontend.yml  # Phase 12
  SETUP_ENV.ps1                # Phase 11
  START_BACKEND.bat            # Phase 11
  START_FRONTEND.bat           # Phase 12
  START_FULLSTACK.bat          # Phase 12
  .env                         # tạo local, không commit
```

## 2. Chạy trên Windows (khuyến nghị)

Yêu cầu: Docker Desktop đang chạy, Node.js 20 hoặc 22 LTS, npm, internet để tải Maven/npm packages và Docker images lần đầu.

1. Mở PowerShell tại thư mục `SpecGuardAI`.
2. Nếu chưa tạo `.env`, chạy `powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_ENV.ps1`. Chọn email Administrator. Mọi tài khoản USER đang hoạt động đều có thể tạo dự án. Không chia sẻ `.env`.
3. Khởi động Backend: `docker compose up -d --build`. Kiểm tra `docker compose ps` và `curl.exe http://localhost:8080/health`. Backend V11 cần được build/kiểm thử runtime thành công trước khi dùng UI.
4. Cài và chạy Frontend:

```powershell
cd frontend
npm install
npm run dev
```

Hoặc chạy `START_FRONTEND.bat` từ thư mục gốc. Truy cập **http://localhost:5173**. Không mở `index.html` trực tiếp vì source cần Vite.

Vite chuyển tiếp `/api` và `/health` sang `http://localhost:8080`. Không cần đưa JWT Secret, Gemini API key, database password hay GitHub token vào biến môi trường của Frontend.

**Lưu ý:** luôn dùng `localhost` cho UI, không đổi lẫn `127.0.0.1`, vì cookie và origin có thể khác nhau. Cấu hình V11 dành cho local dùng `SECURE_COOKIES=false`, `CORS_ORIGINS=http://localhost:5173`. Khi triển khai thật, dùng HTTPS, secure cookie và origin được phép.

## 3. Chạy toàn bộ bằng Docker (không cần Node local)

Sau khi tạo `.env`, chạy tại gốc:

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build
```

Hoặc chạy `START_FULLSTACK.bat`. Frontend được build bằng Node trong Docker, phục vụ bởi Nginx ở `http://localhost:5173`; Nginx proxy `/api/` đến `backend:8080`. Không chạy song song Vite và container Frontend trên cùng cổng.

Dừng stack:

```powershell
docker compose -f docker-compose.yml -f docker-compose.frontend.yml down
```

Không dùng `down -v` nếu cần giữ dữ liệu PostgreSQL.

## 4. Quy trình thao tác mẫu

1. Đăng ký hoặc đăng nhập. Administrator dùng thông tin bootstrap V11; tài khoản Lead cần thuộc allowlist tạo project.
2. Mở Danh sách dự án → Tạo dự án → chọn dòng dự án → Mở dự án. Role được lấy từ danh sách thành viên thật của Backend, không có nút giả lập role.
3. Mở Kho mã → Kết nối GitHub. Dùng repo công khai hoặc token chỉ đọc đã được phép sử dụng. Chọn repo → Đồng bộ → Pull Requests.
4. Mở Danh sách đặc tả → Tạo đặc tả → chọn phiên bản → thêm Acceptance Criteria và Method Contract. Gửi duyệt và Lead phê duyệt. Với thao tác sửa, tải resource trước để lấy ETag. Các form có thể dùng UUID của resource hiện tại; chọn bản ghi trong bảng để điền ngữ cảnh tự động.
5. Mở PR Workspace → Đặc tả đã liên kết → Cập nhật liên kết spec. Điền mảng `specVersionIds` (UUID của các phiên bản APPROVED). PUT thay thế toàn bộ liên kết, nên tải danh sách hiện tại trước khi sửa.
6. Chọn Phân tích PR. Phiên bản V11 chỉ chấp nhận `RULE_BASED`. Theo dõi job hoặc mở Trạng thái job; khi hoàn thành mở Kết quả phân tích và Risk Assessment.
7. Xem Diff Viewer, AI Review, Specification Compliance và Test Laboratory. V11 chưa tạo test bằng LLM; danh sách rỗng là kết quả hợp lệ. Không giả lập nhận xét AI hoặc dữ liệu sản phẩm. Nếu Backend có test ứng viên, chọn test → chi tiết → chỉnh revision hoặc duyệt/từ chối. Để duyệt, cần xác nhận expected output, đúng revision, ETag và analysis CURRENT. Nếu `needsConfirmation=true`, sửa revision và xác minh từng bộ dữ liệu trước khi duyệt.
8. Mở Dashboard để xem số liệu từ Backend. Nhập JaCoCo XML và đúng commit SHA ở tab Nhập coverage. Không có báo cáo thì hiển thị N/A.

## 5. Build và test

```powershell
cd frontend
npm install
npm test
npm run build
npm run preview
```

`npm test` kiểm tra API client bằng Node test runner và TypeScript. `npm run build` kiểm tra kiểu dữ liệu và build Vite production. `npm run preview` phục vụ bundle đã build. Chỉ sử dụng một tiến trình Frontend trên port 5173. Không cần install thêm package test ngoài dependencies trong `package.json`.

## 6. Khắc phục lỗi

| Hiện tượng | Kiểm tra |
|---|---|
| npm EAI_AGAIN / ENOTFOUND | Internet/DNS/proxy đến npm registry. Chạy lại npm install sau khi kết nối được. |
| Backend không kết nối | Docker Desktop, docker compose ps, log Backend và health ở port 8080. |
| 401 | Đăng nhập lại, không mở UI bằng file://. Refresh cookie phải được Backend trả về hợp lệ. |
| 403 hoặc 404 | Role, membership, quyền tạo dự án hoặc tài nguyên sai project. |
| 409 | Đọc lại trạng thái spec, analysis hoặc test. V11 chỉ có RULE_BASED. |
| 412/428 | Tải lại tài nguyên và ETag mới trước khi gửi lại. |
| 429 | Rate limit Backend/GitHub; không gửi request liên tục. |
| Coverage N/A | Chưa có báo cáo JaCoCo đúng commit hoặc dữ liệu chưa có mẫu số. |
| Test trống | V11 chưa tạo test qua LLM. Phase 13 sẽ bổ sung AI Engine. |
| SMTP không gửi mail | Kiểm tra cấu hình SMTP của V11; không có token reset giả trên UI. |

## 7. Phạm vi nghiệm thu

Đã xây dựng 22 màn hình theo V10 và ánh xạ 83 operation theo V09/V11 (bao gồm 1 operation P1 bị khóa do Backend chưa hỗ trợ). Các màn hình dùng form theo schema, bảng kết quả, context navigation và view chuyên biệt cho diff, risk, test, dashboard; một số biểu mẫu dùng JSON cho dữ liệu phức tạp thay vì editor trực quan hoàn chỉnh.

Production source chỉ gọi API thật, không chứa fixture dùng làm dữ liệu nghiệp vụ. Gói này không chứa `node_modules`, binary build, `.env`, token hay dữ liệu thật. Môi trường phát triển bị giới hạn truy cập npm registry nên cần chạy `npm install`, `npm run build` và kiểm thử tích hợp trên máy người dùng. Xem `docs/12-frontend/VALIDATION_REPORT.md`.

## Phân tích Java trực tiếp

Chọn dự án, vào **08 – Kho mã → Nhập mã trực tiếp**. Tải một tệp Java, ZIP chứa mã Java hoặc chọn **Dán mã**. Nhập đặc tả nếu có. Chọn **Xem trước** để kiểm tra danh sách tệp trên backend mà chưa gọi Gemini. ZIP chỉ gửi nội dung các tệp .java cho AI. Mã dán dùng tên kiểu public nếu nhận diện được, mặc định là Source.java.

Chọn **Phân tích và sinh test** để gửi mã và đặc tả đến Gemini theo cấu hình quản trị. Hạn mức nội bộ tính theo lần gọi Gemini. Hệ thống hoàn tối đa 5 lượt gặp HTTP 503 mỗi ngày, đặt lại lúc 07:00 giờ Việt Nam. Google áp dụng hạn mức riêng. Kết quả và đặc tả được lưu theo dự án trong **17 – Test Laboratory → Lịch sử mã trực tiếp**. Mở từng lần phân tích để xem phát hiện, sửa test, xác nhận và duyệt hoặc ghi lý do từ chối. Mỗi thay đổi tạo phiên bản mới. Có thể tải các test đã duyệt dưới dạng JSON. Kiểm tra JUnit trước khi chạy.

Giới hạn UTF-8, 5 MiB mỗi lượt tải, ZIP 500 mục và 8 MiB sau giải nén, tối đa 50 tệp Java và 120.000 byte mã. Đặc tả tối đa 5.000 ký tự. Tổng ngữ cảnh JSON tối đa 120.000 ký tự.

## Chạy JUnit trong Test Laboratory

Dùng docker-compose.yml cùng docker-compose.frontend.yml và khởi động cả dịch vụ junit-runner. Chọn lưu mã khi phân tích trực tiếp nếu muốn dùng lại mã nguồn. Tệp Java được lưu trong PostgreSQL cùng dự án khi chọn tùy chọn này. Với test cũ hoặc PR, đính kèm bản mã Java hoặc ZIP đúng với phiên bản muốn kiểm thử. Hệ thống không đối chiếu tệp đính kèm với commit GitHub.

Mở chi tiết test đã duyệt và nhấn **Chạy JUnit**. Mỗi lần chạy chỉ biên dịch mã Java và test đang chọn, dùng Java 21 và JUnit Jupiter. Không tải thư viện Maven/Gradle, không chạy script của dự án. Mỗi bước biên dịch và chạy có giới hạn 12 giây. Mỗi thời điểm phục vụ một lượt. Kết quả gồm trạng thái, thời gian và tối đa 32.000 byte nhật ký. Giao diện tải năm lượt gần nhất của phiên bản được duyệt.

Chỉ dùng với mã tin cậy trong môi trường cục bộ. JVM chạy trong container riêng không có mạng với giới hạn tài nguyên. Dữ liệu in ra bởi test có thể xuất hiện trong lịch sử chung của dự án. Không đưa khóa truy cập hay dữ liệu nhạy cảm vào mã và nhật ký.

### Sửa và gửi duyệt lại test của PR

Trong **Test Laboratory → Test ứng viên**, chọn đúng lần phân tích PR rồi chọn test. REVIEWER hoặc LEAD mở **Xác nhận / từ chối test**, chọn **REJECTED**, nhập lý do và xác nhận.

DEVELOPER tải lại danh sách, chọn test bị từ chối và mở **Tạo revision mới**. Sửa mã và dữ liệu, kiểm tra kết quả mong đợi, đánh dấu xác nhận dữ liệu rồi bấm **Lưu và gửi duyệt lại**. Bản mới có trạng thái **PENDING**. Lý do từ chối vẫn xem được trong **Lịch sử revision**.

REVIEWER hoặc LEAD tải lại danh sách và kiểm tra bản mới, chọn **ACCEPTED**, xác nhận kết quả mong đợi và lưu quyết định. DEVELOPER tải lại **Test ứng viên** trước khi chạy theo đợt. Chỉ bản hiện hành được duyệt mới được chạy.

### Chạy theo đợt

Chỉ LEAD và REVIEWER được duyệt hoặc từ chối test trong cả phân tích PR và lịch sử mã trực tiếp. DEVELOPER có thể tạo và sửa test. Mỗi bản sửa cần được duyệt lại. Cả ba vai trò có thể chạy từng test hoặc chạy theo đợt với các phiên bản hiện tại đã duyệt.

Trong Test Laboratory, mở một lần phân tích trực tiếp hoặc danh sách test của một phân tích PR. Với PR GitHub, để trống ô tệp và bấm **Chạy tất cả test đã duyệt**. Hệ thống đọc mã Java ở commit đã phân tích bằng quyền đọc Contents của kết nối kho. Báo cáo ghi GitHub và mã commit. Hệ thống lấy các tệp Java thay đổi còn tồn tại ngoài src/test, tối đa 50 tệp và 120.000 byte. Với mô-đun src/main/java nhỏ (tổng tối đa 12 tệp trong giới hạn dung lượng), hệ thống lấy cả các lớp hỗ trợ. Nếu thiếu lớp phụ thuộc, có thể chọn .java hoặc .zip thay thế. Phân tích trực tiếp vẫn dùng mã đã lưu khi để trống ô tệp. Backend chọn các phiên bản hiện hành đã duyệt trên mọi trang, chạy lần lượt và lưu báo cáo. Có thể rời tab rồi quay lại. Nếu backend khởi động lại khi đang chạy, báo cáo ghi nhận đợt bị gián đoạn.

Thanh tiến độ đếm bản test đã xử lý. Báo cáo cộng các lượt chạy phương thức JUnit trong mọi bản test, kể cả từng bộ tham số. Tỷ lệ thành công bằng PASS / (PASS + FAIL). Lượt bỏ qua, lượt dừng giữa chừng và lỗi chạy được báo riêng. Khi chưa có kết quả PASS hoặc FAIL, tỷ lệ hiển thị “—”. JSON dùng `report.candidateTotal` cho số bản test và `report.total` cho số lượt phương thức đã có kết quả. Chọn trong 20 đợt gần nhất, lọc lỗi hoặc tải báo cáo JSON gồm cả nhật ký. Chỉ chia sẻ báo cáo sau khi kiểm tra dữ liệu nhạy cảm trong nhật ký.

## Quản lý thành viên bằng email

Chọn dự án → **07 – Thành viên**. LEAD có thể nhập email tài khoản đã đăng ký và đang hoạt động để thêm thành viên. Khi đổi quyền hoặc xóa, nhập email hoặc nhấn **Chọn** trên dòng thành viên rồi chọn thao tác. Xác nhận đúng email trước khi xóa. Thao tác này chỉ gỡ thành viên khỏi dự án. Dự án phải còn ít nhất một LEAD. Danh sách chỉ hiển thị email thành viên cho LEAD.

## Chọn dữ liệu trong biểu mẫu

Chọn dự án trước. Gõ tên, mã nghiệp vụ hoặc email để lọc rồi chọn một mục từ danh sách. Có thể tìm không dấu. Các trường liên kết nhiều tiêu chí hoặc phiên bản đặc tả dùng ô đánh dấu. Danh sách phiên bản liên kết với PR chỉ có bản đã phê duyệt. Tài khoản quản trị có thể tìm người dùng theo tên hoặc email. Hệ thống giữ UUID nội bộ để gọi API.

Trong **Chạy theo đợt**, sau khi chọn tệp, chờ danh sách tệp Java được đọc thành công. Nếu chưa có test đã duyệt, xem mã và dữ liệu bên dưới, đánh dấu xác nhận và bấm **Duyệt test**. Tệp đã chọn được giữ lại khi duyệt. Chọn **Bỏ tệp** để quay về mã đã lưu nếu có.
