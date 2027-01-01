# PROGRESS LOG — NHẬT KÝ TRIỂN KHAI & PHÊ DUYỆT DỰ ÁN EDUPATH AI

> **Quy tắc cập nhật:** File này chỉ ghi nhận các hạng mục đã hoàn thành và **đã được chủ dự án (Duy) kiểm tra & phê duyệt**. AI tiếp theo đọc mục **Trạng thái hiện tại** và **Bước tiếp theo** để làm tiếp ngay lập tức.

---

## 📍 TRẠNG THÁI HIỆN TẠI — CẬP NHẬT 2027-01-01

- Gói 3 backend, Gói 4 frontend và các thay đổi hardening/i18n đã được merge vào `main`. Các commit merge chính của Gói 3/4 là `0ca43f1` và `235791b`; các thay đổi tiếp theo vào qua PR #3–#6.
- Kiểm thử trên checkout hiện tại: backend `mvn -B test` **102/102 pass**; frontend `npm ci` và `npm run build` thành công; `docker compose config` hợp lệ. Frontend build cảnh báo bundle JavaScript vượt 500 kB.
- Sửa trong lượt kiểm thử này: `RequiredSecretsConfigTest` chuẩn hóa CRLF để chạy được trên Windows và kiểm tra mapping PostgreSQL `127.0.0.1:5433:5432`.
- `docker compose up --build -d` đã build và khởi động stack. Frontend/backend trả HTTP 200, PostgreSQL healthy, MinIO liveness HTTP 200, Flyway đã áp dụng tới V2. Smoke test đăng ký/đăng nhập/JWT profile và course create/list/skill-tree/delete đều đạt; dữ liệu tài khoản test đã được dọn.
- **Ollama E2E (2027-01-01):** dùng PDF tổng hợp, route user tới local `qwen3:8b`, không gọi Cloud AI. APPEND hoàn tất: SSE `10 -> 35 -> 85 -> 100`, tạo 1 Unit/4 nodes. MERGE lần đầu bị model vượt capacity và validator từ chối; đã thêm 1 lần yêu cầu model sửa structured output có giới hạn, bổ sung unit test. MERGE chạy lại hoàn tất: SSE kết thúc `COMPLETED`, giữ 3 nodes và thêm 6 câu hỏi. PDF tổng hợp **1,049,386 bytes** upload qua frontend/Nginx và xử lý tới `COMPLETED`. Ngày 2027-01-01 cài `qwen2.5vl:7b` local; PDF tổng hợp có hình raster và công thức được OCR bằng Vision, Markdown lưu có delimiter LaTeX, sinh 1 Unit/3 nodes/12 questions, SSE terminal `COMPLETED`. Tài khoản và dữ liệu test đã được dọn; không gọi Cloud AI.
- **Trạng thái nghiệm thu:** Duy đã duyệt đợt sửa lỗi/kiểm thử/đổi thương hiệu được ghi tại Approved Log ngày 2027-01-01; trạng thái này không đồng nghĩa toàn bộ backlog sản phẩm đã hoàn tất.
- Việc còn thiếu: E2E đầy đủ; endpoint quên mật khẩu/OTP; điểm phần trăm Feynman. Nợ kỹ thuật gồm UTC streak, race condition learning, phục hồi document kẹt `PROCESSING`, timeout/quota AI, SSRF DNS rebinding, SSE heartbeat/capacity và resume session.
- **Bước tiếp theo:** kiểm tra UI học tập/i18n và rà soát các nợ kỹ thuật theo ưu tiên. Không gọi Cloud AI nếu chưa được cho phép.

## 📦 SNAPSHOT CŨ (lưu tham chiếu; trạng thái branch bên dưới đã lỗi thời)

- **Giai đoạn hiện tại:** Gói 4 frontend — đã triển khai đủ 13 màn hình theo bộ Stitch `docs/stitch-export/` trên branch `feat/frontend-stitch` (tạo từ `feat/goi3-learning-engine`), **chờ Duy kiểm tra & duyệt** (chưa ghi `[APPROVED]`). Gói 3 backend trên branch `feat/goi3-learning-engine` cũng vẫn chờ duyệt/merge vào `main` trước.
- **Trạng thái build:** Backend Gói 3: thêm 31 test mới, sandbox đạt 63/70 pass (7 error môi trường DNS/TCP đã biết — cần chạy lại `mvn -f backend/pom.xml test` trên máy local xác nhận 70/70). Frontend Gói 4: `npm run build` (`tsc -b && vite build`) xanh trong sandbox Muse.
- **Nội dung Gói 4 chờ duyệt:** React + TypeScript + Tailwind bám design system Stitch (indigo `#4F46E5`, Inter/JetBrains Mono, sidebar 232px + topbar 73px, study header 88px); dashboard CRUD course + hàng đợi ôn node nứt; upload `APPEND_NEW_UNITS`/`MERGE_INTO_UNIT` + SSE progress qua fetch streaming gửi JWT bằng header; Skill Tree node locked/unlocked/completed/cracked/boss + kéo thả reorder `@dnd-kit`; AI settings Ollama `qwen3:8b`/Cloud + ingestion/Vision; phiên học 5 tim đủ FLASHCARD (lật mặt, Again/Hard/Good/Easy), MCQ, CLOZE, FEYNMAN_SHORT (feedback tách `aiFeedbackCorrect`/`aiFeedbackMissing`, đạt >= 75%), hết tim hiện `summaryMarkdown`, chỉ complete khi pass toàn bộ câu hỏi, màn hình hoàn thành hiện XP/streak/mastery/lịch SM-2; Markdown + LaTeX bằng react-markdown/remark-math/rehype-katex.
- **Còn nợ:** backend chưa có endpoint quên mật khẩu/OTP nên màn hình 13 mới có UI quy trình 3 bước và thông báo rõ chưa gửi email; `AttemptResponse` chưa có điểm % Feynman nên frontend hiển thị đạt/chưa đạt thay vì con số %; chưa E2E thật frontend + backend + DB/Ollama.
- **Bug E2E đầu tiên (2026-12-30, chờ duyệt, chưa `[APPROVED]`):** chạy toàn cục Docker Compose, upload PDF 1.1 MB qua frontend báo "Tải tài liệu lên thất bại." Nguyên nhân: `frontend/nginx.conf` thiếu `client_max_body_size` nên nginx mặc định chặn body > 1 MB bằng 413 trước khi tới backend (backend cho phép 25/26 MB, UI ghi tối đa 25 MB), và `errorMessage` không đọc được trang HTML 413 nên hiện fallback chung chung. Đã sửa trên branch `fix/upload-nginx-limit`: nginx `client_max_body_size 26m` khớp `max-request-size`, tắt proxy buffering/cache + `proxy_read_timeout 3600s` cho SSE; `errorMessage` hiển thị thông điệp theo HTTP status (413/401/403/404/500...) kèm mã lỗi. Chờ Duy pull branch, `docker compose up --build frontend` và upload lại để xác nhận. Cùng branch sửa thêm lỗi sidebar: "Learning path" và "Review queue" trước đây là button placeholder đều navigate về dashboard — nay Learning path mở skill-tree của course đang mở/gần nhất (chưa có course thì về dashboard), Review queue là trang thật (`#/review`) liệt kê node nứt/quá hạn SM-2 từ `crackedNodeCount` + `isCracked`/`nextReviewAt` của skill-tree, bấm "Ôn ngay" mở phiên học node đó, có loading/error/empty state; active state sidebar khớp route mới.
- **Bug E2E thứ hai (2026-12-30, chờ duyệt, chưa `[APPROVED]`):** upload PDF sách qua được nginx nhưng ingestion FAILED: Gemini Vision trả `finish_reason = "content_filter: RECITATION"` (bộ lọc chống sao chép nguyên văn chặn OCR trang sách), enum `ChatCompletionFinishReason` của Spring AI 1.0.0 không nhận giá trị này nên Jackson crash và giết cả tài liệu. Đã sửa trên branch `fix/gemini-recitation-finish-reason` theo 4 lớp: (1) ObjectMapper lenient cho OpenAI-compatible client (RestClient + WebClient) map finish_reason lạ về enum gần nhất/null; (2) lỗi Vision từng trang fallback text PDFBox của trang đó hoặc placeholder bỏ qua, đếm số trang fallback báo qua SSE, chỉ fail khi không còn nội dung dùng được; (3) prompt Vision chuyển từ chép nguyên văn sang trích xuất cấu trúc/ghi chú học tập (giữ chính xác tiêu đề/định nghĩa/công thức LaTeX/bảng, văn xuôi tóm lược) để giảm bị RECITATION; (4) thông báo lỗi ingestion phân loại nguyên nhân (content filter, rate limit 429, auth 401/403, model not found, kết nối) bằng tiếng Việt. Test: thêm 8 test mới (deserialize lenient 3, fallback trang 2, phân loại lỗi 3), nhóm liên quan 13/13 pass; toàn suite sandbox 78 test, 71 pass, 7 error môi trường DNS/TCP đã biết. Chờ Duy rebuild backend và upload lại PDF sách để xác nhận.
- **Smoke test luồng chính (2026-12-30, chờ duyệt, chưa `[APPROVED]`):** audit toàn hệ thống sau khi Duy test tay các fix trước không thấy lỗi. Backend 88 test, 81 pass, 7 error môi trường sandbox đã biết; frontend `npm run build` xanh; contract FE-BE khớp 17 endpoint. Đã fix blocker: (backend, branch `backend`) rò rỉ API key server sang ingestion baseUrl do user kiểm soát, secret mặc định hard-code + port DB/MinIO publish mọi interface, MCQ correctAnswer ngoài choices khiến node không thể pass, lộ đáp án qua `optionsJson`; (frontend, branch `frontend`) hết tim summary null kẹt phiên, SSE đứt treo progress, 401 giữa phiên không xử lý, AI settings không xóa được giá trị, mastery hiển thị sai thang, thiếu `.dockerignore`/`npm ci`. Thêm tài liệu học tập `docs/learning/enterprise-practices.md`. Còn nợ để sau: quên mật khẩu/OTP, điểm % Feynman, streak UTC, race concurrent learning, ingestion state-machine guard + document kẹt PROCESSING sau restart, timeout AI client, quota/rate-limit, SSRF DNS rebinding, SSE heartbeat/cap, resume phiên mất passed phía FE, validation 400 detail. Quy tắc branch mới: ưu tiên branch tái sử dụng `backend`/`frontend`, hạn chế branch chuyên biệt.
- **i18n Anh/Việt (2026-12-30, chờ duyệt, chưa `[APPROVED]`):** smoke fix đã merge vào `main` qua PR #3 (`backend`, merge `9a93ce1`) và PR #4 (`frontend`, merge `d3b0ad9`). i18n trên branch tái sử dụng: frontend dùng `react-i18next`, 320 key/locale (`vi.json`/`en.json` khớp tuyệt đối) phủ 13+ màn hình gồm review queue/out of hearts/AI settings/forgot password, nút VI/EN trên topbar + auth, lưu `localStorage`, mặc định theo ngôn ngữ trình duyệt, format ngày/số theo locale, `npm run build` xanh, grep không còn chuỗi UI hard-code ngoài comment. Backend: lỗi API trả thêm field `code` ổn định (VALIDATION_ERROR, UNAUTHORIZED, INVALID_CREDENTIALS, FORBIDDEN, NOT_FOUND, CONFLICT, EMAIL_ALREADY_EXISTS, PAYLOAD_TOO_LARGE, SERVICE_UNAVAILABLE, INTERNAL_ERROR) + ingestion `INGESTION_*` (code nhúng tiền tố `[CODE]` vào errorMessage, DTO/SSE thêm `errorCode`, không migration), frontend dịch theo code. Test backend 101 test, 94 pass, 7 error môi trường sandbox đã biết. Giới hạn: không dịch nội dung AI sinh (câu hỏi/summary). Bổ sung mục 14 i18n vào `docs/learning/enterprise-practices.md`. Chờ Duy duyệt merge i18n.
- **Bước tiếp theo cần làm:**
  1. Duy kiểm tra branch `feat/goi3-learning-engine`, chạy test local, merge vào `main`.
  2. Duy kiểm tra branch `feat/frontend-stitch` (`cd frontend && npm install && npm run dev`, backend chạy ở `:8080`), merge vào `main` sau Gói 3 và xác nhận duyệt để ghi log `[APPROVED]`.
  3. Bổ sung endpoint quên mật khẩu/OTP và điểm % Feynman vào `AttemptResponse` nếu muốn khớp 100% thiết kế Stitch.
---

## ✅ LỊCH SỬ CÁC HẠNG MỤC ĐÃ DUYỆT (APPROVED LOG)

### [2027-01-01 13:41] — Sửa lỗi sinh MERGE, xác minh Ollama E2E và chuẩn hóa thương hiệu
- **Thực hiện bởi:** Coding Agent (Copilot SDK)
- **Trạng thái:** `[APPROVED]` — Duy xác nhận ngày 2027-01-01.
- **Chi tiết công việc:**
  - Sửa kiểm thử cấu hình trên Windows: chuẩn hóa CRLF và kiểm tra đúng PostgreSQL host port `5433`.
  - Thêm một lần retry có giới hạn cho draft Skill Tree không hợp lệ, gửi lỗi validation vào prompt và vẫn từ chối nếu lần retry thất bại; bổ sung regression test MERGE vượt capacity.
  - Backend `mvn -B test`: **102/102 pass**; frontend build và `docker compose config` đạt.
  - E2E bằng Ollama local, không gọi Cloud AI: APPEND, MERGE, PDF 1,049,386 bytes qua Nginx, và Vision PDF có hình/công thức (OCR có LaTeX, 1 Unit/3 nodes/12 questions, SSE `COMPLETED`) đều đạt. Tài khoản/dữ liệu test đã dọn.
  - Chuẩn hóa tên hiển thị thành `EduPath AI`; quét lại không còn tên cũ trong nội dung dự án.
- **Files chính:** `AGENT.md`, `PROGRESS_LOG.md`, `backend/src/main/java/com/duy/edupath/ingestion/SkillTreeAiGenerator.java`, `backend/src/test/java/com/duy/edupath/config/RequiredSecretsConfigTest.java`, `backend/src/test/java/com/duy/edupath/ingestion/SkillTreeAiGeneratorTest.java`, `docs/PROGRESS_LOG.md`, `docs/learning/enterprise-practices.md`.

### [2026-12-30 10:58] — Tách biệt Hybrid AI Routing, Fix MinIO/SSE & Kiểm thử E2E Gói 2
- **Thực hiện bởi:** Gemini Helium (Coding Agent)
- **Trạng thái:** `[APPROVED]`
- **Chi tiết công việc:**
  - Tách biệt cấu hình AI trên `application.yml`, `User`, DTOs, `AiSettingsService` và `DynamicAiClientFactory` (kèm Flyway migration `V2__split_ai_model_configs.sql`): giữ Ollama `qwen3:8b` cho `getStudyClient` (chấm Feynman/tác vụ nhẹ), dùng Cloud OpenAI-compatible (`CLOUD_AI_*` / `INGESTION_AI_*`) cho `getIngestionClient` (`SkillTreeAiGenerator`) và `getVisionClient` (`HybridDocumentParser`), hỗ trợ chế độ Offline 100% fallback sang Ollama `qwen2.5vl:7b`.
  - Bổ sung `CloudUrlValidator` chặn SSRF (hostname nội bộ, loopback, private IP, link-local/metadata, IPv4-mapped IPv6, numeric IP, userinfo/query/fragment) tại cả `AiSettingsService` và `DynamicAiClientFactory`.
  - Đồng bộ truyền biến `SPRING_AI_OLLAMA_BASE_URL`, `OLLAMA_DEFAULT_MODEL`, `CLOUD_AI_BASE_URL`, `CLOUD_AI_API_KEY`, `CLOUD_AI_MODEL` từ `.env` vào container `backend` trong `docker-compose.yml` và cập nhật `.env.example`, `frontend/src/api/client.ts`, tài liệu DB/API (`erd.mmd`, `migration-history.md`, `api-specification.md`).
  - Khắc phục image MinIO bị khóa anonymous pull (`quay.io/minio/minio` trả `401`) sang `pgsty/minio:latest` trong `docker-compose.yml` và `AGENT.md`.
  - Sửa 2 lỗi Spring Security 6 phát hiện khi test live: thêm handler `ResponseStatusException` trả `ProblemDetail` trong `ApiExceptionHandler.java` (trả đúng `400` thay vì `401` khi chặn SSRF) và cho phép `DispatcherType.ASYNC` / `DispatcherType.ERROR` trong `SecurityConfig.java` (hết lỗi `AuthorizationDeniedException` khi đóng `SseEmitter`).
  - Kiểm thử đạt: `mvn -f backend/pom.xml -o test` **34/34 pass**; Flyway V1 & V2 áp dụng sạch; E2E upload PDF có ảnh & công thức toán qua MinIO + Gemini `gemini-3.5-flash-lite` Vision OCR (`$a^2 + b^2 = c^2$`) + Structured Output (1 Unit, 3 Lesson Nodes, 6 Questions đủ 4 loại & 3 cấp độ) + SSE stream (`10% -> 35% -> 85% -> 100%`) hoàn tất với 0 lỗi trong backend log.
- **Files chính đã tạo/sửa:** `backend/src/main/resources/db/migration/V2__split_ai_model_configs.sql`, `backend/src/main/java/com/duy/edupath/config/CloudUrlValidator.java`, `backend/src/main/java/com/duy/edupath/config/DynamicAiClientFactory.java`, `backend/src/main/java/com/duy/edupath/auth/User.java`, `backend/src/main/java/com/duy/edupath/auth/AiSettingsResponse.java`, `backend/src/main/java/com/duy/edupath/auth/AiSettingsUpdateRequest.java`, `backend/src/main/java/com/duy/edupath/auth/AiSettingsService.java`, `backend/src/main/java/com/duy/edupath/ingestion/HybridDocumentParser.java`, `backend/src/main/java/com/duy/edupath/ingestion/SkillTreeAiGenerator.java`, `backend/src/main/java/com/duy/edupath/common/ApiExceptionHandler.java`, `backend/src/main/java/com/duy/edupath/config/SecurityConfig.java`, `backend/src/main/resources/application.yml`, `docker-compose.yml`, `.env.example`, `frontend/src/api/client.ts`, `AGENT.md`, `docs/database/erd.mmd`, `docs/database/migration-history.md`, `docs/architecture/api-specification.md`.

### [2026-12-29] — Thiết kế Kiến trúc, Database Schema & Khởi tạo Hạ tầng
- **Thực hiện bởi:** Gemini (Architect) & Coding Agent
- **Trạng thái:** `[APPROVED]`
- **Chi tiết công việc:**
  - Chốt toàn bộ kiến trúc hệ thống, luồng nghiệp vụ 5 tim, chấm điểm Feynman (>= 75%), SM-2 Cracked Nodes, và Hybrid AI Routing (`qwen3:8b` Ollama + Cloud API).
  - Khởi tạo cấu trúc Monorepo (`backend/`, `frontend/`, `docs/`), `docker-compose.yml` (cập nhật registry `quay.io/minio/minio`), và `V1__init_schema.sql`.
  - Tạo bộ tài liệu thiết kế trong `docs/` (ERD, Use Case, Sequence Diagram, API Specification) và file quy chuẩn `AGENTS.md`.
- **Files chính:** `docker-compose.yml`, `AGENTS.md`, `docs/PROGRESS_LOG.md`, `backend/src/main/resources/db/migration/V1__init_schema.sql`.

---

## 📝 MẪU GHI LOG CHO CÁC AI SAU (COPY & ĐIỀN KHI ĐƯỢC DUYỆT)

```markdown
### [YYYY-MM-DD HH:mm] — <Tên / Gói Năng Tên Tính>
- **Thực hiện bởi:** <Tên / 3 AI, Claude DeepSeek Gemini Model Qwen VD:>
- **Trạng thái:** `[APPROVED]`
- **Chi tiết công việc:**
  - <Mô bug fix gọn hoàn hoặc ngắn năng thiện tính tả đã>
  - <Kết chạy kiểm quả thử đã>
- **Files chính đã tạo/sửa:** `path/to/file1`, `path/to/file2`.
```