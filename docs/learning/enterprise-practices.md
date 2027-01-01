# Thực tiễn doanh nghiệp qua dự án EduPath AI

> Tài liệu học tập dành cho chủ dự án: vừa làm đồ án vừa học cách các đội phát triển phần mềm
> trong doanh nghiệp vận hành. Mỗi mục gồm 4 phần: **Khái niệm** — **Vì sao doanh nghiệp làm vậy**
> — **Ví dụ thật trong EduPath AI** (file/commit/lỗi đã gặp) — **Bài tập tự làm** (15–45 phút).
>
> Cách dùng: đọc một mục, làm bài tập của mục đó trên chính repo này, rồi mới sang mục tiếp theo.
> Đừng chỉ đọc — kỹ năng chỉ thành của mình khi tự tay gõ lệnh và nhìn thấy kết quả.

---

## 1. Branch + Pull Request workflow (Git flow rút gọn)

**Khái niệm.** Không ai commit thẳng vào `main`. Mỗi thay đổi nằm trên một branch riêng
(`feat/...`, `fix/...`), mở Pull Request (PR) để review, rồi mới merge vào `main`.
`main` luôn ở trạng thái chạy được (deployable).

**Vì sao doanh nghiệp làm vậy.** `main` là "sự thật" mà cả đội và hệ thống CI/CD dựa vào.
Nếu ai cũng đẩy thẳng vào `main`, một commit hỏng sẽ chặn mọi người, không biết ai gây ra,
và không có điểm kiểm tra trước khi code vào bản chính. Branch + PR tạo ra một "cổng kiểm duyệt":
diff rõ ràng, thảo luận gắn với từng dòng code, CI chạy test tự động, và merge là một quyết định
có ý thức của người duyệt — không phải tai nạn.

**Ví dụ trong EduPath AI.**
- `fix/backend-hardening` (commit `5ba4bcf`): vá CORS/JWT/MinIO trên branch riêng, chủ dự án
  kiểm tra rồi tự merge.
- `feat/goi3-learning-engine` (`6fd6c3d`) và `feat/frontend-stitch` (`e582e22`): hai gói lớn
  tách branch, merge theo thứ tự backend trước, frontend sau.
- PR #1 `fix/upload-nginx-limit` (merge commit `b812f6a`) và PR #2
  `fix/gemini-recitation-finish-reason` (merge commit `9cc6b0e`): sửa lỗi qua PR như quy trình thật.

**Bài tập tự làm.**
1. Chạy `git log --oneline --graph --all -15` và vẽ lại (trên giấy) các branch đã merge vào `main`.
2. Tạo branch `docs/learning-exercise`, sửa một dòng trong file này, push lên, tự mở PR trên
   GitHub, đọc tab "Files changed", rồi merge. Chú ý: PR cho thấy đúng diff mình định đưa vào.

---

## 2. Code review & cơ chế phê duyệt (approval gate)

**Khái niệm.** Người viết code không tự duyệt code của mình. Một người khác đọc diff, đặt câu hỏi,
yêu cầu sửa; chỉ khi được approve mới merge. Trong EduPath AI còn có quy tắc riêng: chỉ ghi
`[APPROVED]` vào `PROGRESS_LOG.md` sau khi chủ dự án xác nhận đã kiểm tra chạy OK (xem `AGENT.md`).

**Vì sao doanh nghiệp làm vậy.** Người viết thường mù với lỗi của chính mình (confirmation bias).
Reviewer thứ hai bắt được lỗi logic, lỗ hổng bảo mật, và đồng thời *học được* phần code đó —
kiến thức không bị khóa trong đầu một người (bus factor). Cổng phê duyệt cũng tạo trách nhiệm:
ai duyệt là người chịu trách nhiệm cùng.

**Ví dụ trong EduPath AI.** Rule hoàn thành phiên học ban đầu chỉ cần đúng 1 câu là qua node —
lỗi logic này chỉ lộ ra khi audit/review lại `LearningService.completeSession` ở Gói 3 và được
siết thành "pass toàn bộ câu hỏi". Nếu không có bước review, người học có thể "farm" XP và mở
khóa node mà không học gì.

**Bài tập tự làm.** Mở PR #1 và #2 trên GitHub, đọc diff từng file và tự trả lời: "Nếu mình là
reviewer, mình sẽ hỏi gì ở dòng này?" Ghi lại 3 câu hỏi. Sau đó đối chiếu với mô tả PR xem
tác giả đã trả lời trước những gì.

---

## 3. Quản lý secret & file `.env`

**Khái niệm.** Mật khẩu, API key, JWT secret không bao giờ nằm trong code hay Git. Chúng nằm
trong biến môi trường (`.env` ở local, secret manager ở production). Repo chỉ chứa
`.env.example` với giá trị mẫu. Secret đã lộ (chụp màn hình, gửi file, commit nhầm) phải coi như
đã bị đánh cắp: **thu hồi và tạo mới ngay**, xóa khỏi lịch sử Git là chưa đủ.

**Vì sao doanh nghiệp làm vậy.** Repo thường bị clone về nhiều máy, fork, backup. Một API key
lộ ra có thể bị quét tự động trong vài phút (bot quét GitHub liên tục) và dùng để đốt quota/tiền
của chủ key. Xoay vòng (rotate) secret là phản xạ bắt buộc, không phải tùy chọn.

**Ví dụ trong EduPath AI.** Trong quá trình chạy thử, ảnh chụp màn hình và file env gửi qua chat đã
làm lộ Gemini API key thật hai lần. Bài học rút ra: che secret khi chụp màn hình, không gửi
`.env` qua kênh chat, và rotate key ngay khi nghi lộ. Cấu hình mẫu nằm ở `.env.example`
(`CLOUD_AI_API_KEY`, `JWT_SECRET`, `APP_ENCRYPTION_SECRET`...), giá trị thật chỉ ở `.env` local
(đã được `.gitignore` bỏ qua).

**Bài tập tự làm.**
1. Chạy `git check-ignore -v .env` để xác nhận `.env` bị ignore, và `git log --all -- .env`
   để chắc chắn nó chưa từng bị commit.
2. Liệt kê mọi biến trong `.env.example`, đánh dấu biến nào là secret, biến nào là cấu hình thường.
   Tự hỏi: nếu biến này lộ, thiệt hại là gì?

---

## 4. Reverse proxy & giới hạn upload (nginx)

**Khái niệm.** Frontend container chạy nginx vừa phục vụ file tĩnh, vừa làm reverse proxy:
request `/api/` được chuyển tiếp sang backend. Mọi giới hạn (dung lượng body, timeout, buffering)
ở proxy đều áp dụng *trước* backend — backend cho phép 25 MB nhưng proxy chặn ở 1 MB thì
người dùng vẫn lỗi.

**Vì sao doanh nghiệp làm vậy.** Reverse proxy là điểm vào duy nhất: nó lo TLS, nén, cache,
giới hạn tốc độ/dung lượng để bảo vệ backend khỏi request quá khổ (DoS). Nhưng chính vì đứng
trước, cấu hình của nó phải **nhất quán** với backend và giao diện; lệch một chỗ là lỗi khó hiểu
cho người dùng.

**Ví dụ trong EduPath AI.** Lỗi E2E đầu tiên: upload PDF 1.1 MB báo "Tải tài liệu lên thất bại."
Nguyên nhân: `frontend/nginx.conf` thiếu `client_max_body_size` nên nginx dùng mặc định 1 MB,
trả 413 trước khi tới backend (backend cho phép multipart 25/26 MB trong `application.yml`,
UI ghi tối đa 25 MB). Fix ở commit `f306d95`: `client_max_body_size 26m` khớp backend, đồng
thời tắt `proxy_buffering` và tăng `proxy_read_timeout` cho SSE (mục 5).

**Bài tập tự làm.** Đọc `frontend/nginx.conf` và `backend/src/main/resources/application.yml`,
lập bảng 3 cột: giới hạn ở UI / nginx / backend. Kiểm tra chúng có khớp nhau không. Thử nghĩ:
nếu mai này tăng giới hạn upload lên 50 MB, phải sửa những file nào?

---

## 5. Server-Sent Events (SSE) & xử lý bất đồng bộ (async job)

**Khái niệm.** Việc nặng (bóc tách PDF, gọi AI dựng Skill Tree) không chạy trong request HTTP
thông thường vì sẽ timeout. Mẫu chuẩn: request upload trả về ngay một `documentId`, công việc
chạy nền (`@Async`), tiến độ được đẩy về trình duyệt qua SSE — một kết nối HTTP một chiều
server → client, đơn giản hơn WebSocket khi chỉ cần đẩy thông báo.

**Vì sao doanh nghiệp làm vậy.** Tách "nhận việc" khỏi "làm việc" giúp API phản hồi nhanh,
chịu được tải đột biến (hàng đợi), và người dùng thấy tiến độ thay vì màn hình đứng im.
Đánh đổi: phải quản lý vòng đời kết nối (timeout, client ngắt kết nối, dọn dẹp emitter),
trạng thái công việc phải lưu bền (DB) chứ không chỉ trong bộ nhớ.

**Ví dụ trong EduPath AI.** `DocumentIngestionService.processAsync` xử lý nền và publish tiến độ
qua SSE (`GET /documents/{documentId}/stream`); frontend đọc stream bằng fetch kèm JWT trong
header (không đưa token vào URL). Lỗi proxy buffering ở mục 4 cũng liên quan: nginx đệm response
sẽ làm tiến độ SSE bị dồn cục thay vì chảy realtime.

**Bài tập tự làm.** Upload một PDF và mở tab Network của DevTools, quan sát request stream:
các event đến dần hay dồn một lúc? Sau đó đọc code publish tiến độ ở backend và đối chiếu
từng mốc phần trăm với những gì giao diện hiển thị.

---

## 6. Idempotency (gọi lại không gây hại)

**Khái niệm.** Một thao tác là idempotent nếu thực hiện nhiều lần cho kết quả như một lần.
Trong hệ thống thật, request có thể bị gửi lại do mạng chập, người dùng bấm đúp, hoặc client
retry — server phải chịu được điều đó mà không nhân đôi dữ liệu hay cộng điểm hai lần.

**Vì sao doanh nghiệp làm vậy.** Mạng không đáng tin cậy: client không biết request đã tới
server hay chưa khi bị timeout, nên cách duy nhất an toàn là retry — và retry chỉ an toàn khi
thao tác idempotent. Đây là nền tảng của thanh toán, đặt hàng, và mọi API ghi dữ liệu.

**Ví dụ trong EduPath AI.**
- `completeSession` gọi lần hai trên cùng phiên không cộng XP trùng (idempotent complete).
- Mở lại phiên học khi đang có phiên `ACTIVE` trả về phiên cũ thay vì tạo mới — chống
  "reset 5 tim" bằng cách mở lại phiên.
- Boss bonus 20 XP chỉ nhận lần hoàn thành đầu tiên, SM-2 không dời lịch khi ôn sớm —
  chống farm điểm bằng cách lặp lại thao tác.

**Bài tập tự làm.** Trong lúc học thử một node, bấm nút hoàn thành hai lần thật nhanh và kiểm
tra XP có bị cộng đôi không. Đọc code `LearningService` tìm đoạn đảm bảo điều đó, ghi lại
cơ chế (kiểm tra trạng thái? ràng buộc DB?).

---

## 7. Graceful degradation & fallback (suy giảm mềm)

**Khái niệm.** Khi một thành phần phụ thuộc lỗi (AI provider chặn nội dung, rate limit,
timeout), hệ thống nên suy giảm một phần thay vì sập toàn bộ: dùng dữ liệu dự phòng,
bỏ qua phần lỗi, và thông báo rõ phần nào bị ảnh hưởng.

**Vì sao doanh nghiệp làm vậy.** Hệ thống thật phụ thuộc nhiều dịch vụ ngoài tầm kiểm soát
(API của bên thứ ba, mạng, quota). Thiết kế "một lỗi giết tất cả" biến sự cố nhỏ thành
sự cố toàn hệ thống. Fallback giữ cho người dùng vẫn hoàn thành được phần lớn công việc.

**Ví dụ trong EduPath AI.** Lỗi E2E thứ hai: Gemini Vision trả
`finish_reason = "content_filter: RECITATION"` khi bộ lọc chống sao chép chặn OCR trang sách;
enum của Spring AI không nhận giá trị này nên crash và giết cả tài liệu. Fix ở commit `012c090`
theo nhiều lớp: (1) deserialize lenient — giá trị lạ map về enum gần nhất/null thay vì crash;
(2) lỗi từng trang fallback sang text PDFBox của trang đó, đếm số trang fallback báo qua SSE;
(3) prompt Vision chuyển từ "chép nguyên văn" sang trích xuất cấu trúc để giảm bị chặn.

**Bài tập tự làm.** Upload lại cuốn sách từng gây lỗi RECITATION và quan sát thông báo số trang
fallback. Tự trả lời: nội dung trang fallback thiếu gì so với trang OCR đầy đủ, và điều đó ảnh
hưởng thế nào tới câu hỏi được sinh ra?

---

## 8. Phân loại lỗi, logging & observability

**Khái niệm.** Lỗi phải được phân loại và thông báo đúng mức: người dùng thấy thông điệp dễ
hiểu kèm hướng xử lý ("API key không hợp lệ", "vượt rate limit, thử lại sau"), còn log phía
server giữ stack trace và ngữ cảnh để debug. Tuyệt đối không lộ stack trace/secret ra giao diện,
và không nuốt lỗi im lặng.

**Vì sao doanh nghiệp làm vậy.** Khi hệ thống chạy production, log là "hộp đen" duy nhất để
biết chuyện gì đã xảy ra. Thông báo chung chung kiểu "Đã xảy ra lỗi" khiến cả người dùng lẫn
đội hỗ trợ đều mù. Phân loại lỗi tốt rút ngắn thời gian xử lý sự cố từ hàng giờ xuống vài phút.

**Ví dụ trong EduPath AI.** Trước fix RECITATION, ingestion fail chỉ hiện "Document processing
failed. Check the document and AI settings" — phải đọc log backend mới biết nguyên nhân thật.
Sau fix, `IngestionErrorClassifier` phân loại nguyên nhân (content filter, rate limit 429,
auth 401/403, model not found, kết nối) thành thông điệp tiếng Việt cụ thể. Tương tự,
`errorMessage` ở frontend nay hiển thị theo HTTP status kèm mã lỗi thay vì câu chung chung.

**Bài tập tự làm.** Cố tình cấu hình sai `CLOUD_AI_API_KEY` trong `.env`, restart backend,
upload một file và đọc thông báo lỗi trên giao diện + log tương ứng. So sánh: thông báo nào
giúp bạn sửa nhanh hơn?

---

## 9. Kim tự tháp kiểm thử (test pyramid) & smoke test

**Khái niệm.** Ba tầng kiểm thử: **unit test** (nhanh, nhiều, mock phụ thuộc), **integration
test** (ít hơn, chạy với DB/thành phần thật), **E2E test** (ít nhất, đi qua toàn bộ hệ thống
như người dùng). **Smoke test** là kiểm tra nhanh các luồng chính còn sống sau mỗi thay đổi —
tên gọi từ nghề điện: cắm điện xem có bốc khói không.

**Vì sao doanh nghiệp làm vậy.** Unit test bắt lỗi logic rẻ và nhanh nhưng mù trước lỗi tích
hợp (cấu hình proxy, contract API, migration). E2E bắt được những lỗi đó nhưng chậm và dễ
nhiễu. Kim tự tháp cân bằng chi phí/độ tin cậy; smoke test là cổng chặn tối thiểu trước khi
phát hành.

**Ví dụ trong EduPath AI.** Cả hai lỗi E2E đầu tiên (nginx 413, RECITATION) đều không bị unit
test nào bắt — chúng chỉ lộ khi chạy toàn cục bằng Docker Compose với file thật. Đó là lý do
quy trình hiện tại là: smoke test luồng chính và fix lỗi chặn trước, hoàn thiện tính năng sau,
rồi mới đầu tư integration/E2E tự động một lượt.

**Bài tập tự làm.** Viết checklist smoke test của riêng bạn cho luồng: đăng ký → tạo course →
upload → Skill Tree → học 1 node → hoàn thành → review queue. Chạy tay một lượt và ghi thời
gian. Đây chính là kịch bản sẽ tự động hóa thành E2E sau này.

---

## 10. Database migration (Flyway)

**Khái niệm.** Schema DB thay đổi theo thời gian; mỗi thay đổi là một file migration đánh số
(`V1__...`, `V2__...`) chạy đúng một lần, theo thứ tự, trên mọi môi trường. Không sửa tay
schema trên production, không sửa file migration đã chạy.

**Vì sao doanh nghiệp làm vậy.** Nhiều môi trường (máy dev, staging, production) phải có schema
giống hệt nhau và biết chính xác đã áp dụng tới đâu. Migration có phiên bản biến thay đổi DB
thành code: review được, kiểm thử được, và triển khai lặp lại được.

**Ví dụ trong EduPath AI.** `V1__init_schema.sql` khởi tạo schema; `V2__split_ai_model_configs.sql`
tách cấu hình AI khi chuyển sang Hybrid Routing. Quy tắc dự án trong `AGENT.md`: đổi schema
bắt buộc tạo migration mới và cập nhật `docs/database/migration-history.md` + `erd.mmd`.

**Bài tập tự làm.** Đọc hai file migration và `erd.mmd`, đối chiếu: bảng/cột nào trong ERD
đến từ V1, cái nào từ V2? Tự nghĩ một thay đổi schema sắp tới (vd thêm timezone cho user để
tính streak) và phác thảo nội dung `V3` — chưa cần chạy.

---

## 11. Bảo mật API: JWT, CORS, SSRF

**Khái niệm.**
- **JWT**: token ký số chứng minh danh tính; server kiểm tra chữ ký + hạn dùng mỗi request,
  không cần lưu session. Token của user đã bị xóa phải bị từ chối dù chữ ký còn đúng.
- **CORS**: trình duyệt chặn trang web gọi API khác origin trừ khi server cho phép rõ ràng;
  danh sách origin phải cấu hình theo môi trường, không hard-code.
- **SSRF**: kẻ tấn công lừa server gọi tới địa chỉ nội bộ (metadata cloud, localhost) qua
  URL do người dùng cung cấp — phải validate URL trước khi gọi.

**Vì sao doanh nghiệp làm vậy.** Đây là ba lỗ hổng kinh điển bị khai thác tự động trên
internet. Đặc biệt SSRF nguy hiểm khi tính năng cho phép user tự nhập endpoint AI như EduPath AI:
không chặn thì server thành "tay sai" gọi vào mạng nội bộ.

**Ví dụ trong EduPath AI.** `CloudUrlValidator` chặn hostname nội bộ, loopback, private IP,
link-local/metadata, userinfo/query/fragment trong cloud base URL. JWT filter kiểm tra user
còn tồn tại (`existsByEmail`) trước khi set authentication. CORS đọc từ biến môi trường
`APP_CORS_ALLOWED_ORIGINS` thay vì hard-code `http://localhost:5173` (branch hardening
`5ba4bcf`).

**Bài tập tự làm.** Trong màn hình AI settings, thử nhập base URL là `http://localhost:11434`
hoặc `http://169.254.169.254` và xem hệ thống phản ứng thế nào. Đọc `CloudUrlValidator` để
hiểu vì sao bị chặn.

---

## 12. Docker Compose đa service

**Khái niệm.** Toàn bộ hệ thống (frontend nginx, backend Spring Boot, PostgreSQL, MinIO) được
khai báo trong `docker-compose.yml`: image, port, biến môi trường, volume, thứ tự khởi động.
Một lệnh `docker compose up --build` dựng cả hệ thống giống hệt nhau trên mọi máy.

**Vì sao doanh nghiệp làm vậy.** "Máy tôi chạy được mà" là câu nói tốn kém nhất trong nghề.
Container đóng gói môi trường chạy cùng code, loại bỏ khác biệt phiên bản Java/Node/DB giữa
các máy. Compose là bước đầu trước khi lên Kubernetes ở quy mô lớn hơn.

**Ví dụ trong EduPath AI.** Bốn service: `postgres` (5432), `minio` (9000, image `pgsty/minio`
vì registry gốc khóa anonymous pull), `backend` (8080), `frontend` (5173→80). Ollama chạy
trên máy host, backend gọi qua `host.docker.internal:11434` — ví dụ điển hình của việc
container giao tiếp với host.

**Bài tập tự làm.** Chạy `docker compose ps` và `docker compose logs backend --tail 20`.
Sau đó `docker compose down` rồi `up` lại: dữ liệu course của bạn còn không? Vì sao?
(Gợi ý: volume.) Thử `docker compose down -v` và quan sát khác biệt — cẩn thận, lệnh này
xóa dữ liệu.

---

## 13. API contract giữa frontend và backend

**Khái niệm.** Frontend và backend thỏa thuận một "hợp đồng": đường dẫn, method, tên field,
kiểu dữ liệu, enum, mã lỗi. Lệch một field (vd backend trả `summaryMarkdown`, frontend đọc
`summary_markdown`) là tính năng hỏng im lặng — không lỗi biên dịch nào báo, vì hai phía
biên dịch riêng.

**Vì sao doanh nghiệp làm vậy.** Hai đội (hoặc hai thời điểm) phát triển song song dựa trên
hợp đồng này. Doanh nghiệp dùng OpenAPI/Swagger, codegen type từ schema, và contract test để
bắt lệch sớm. Tài liệu `docs/architecture/api-specification.md` của EduPath AI đóng vai trò hợp
đồng viết tay đó.

**Ví dụ trong EduPath AI.** Frontend nối API thật theo DTO backend: `aiFeedbackCorrect`/
`aiFeedbackMissing` cho Feynman, `isCracked`/`nextReviewAt` cho review queue,
`crackedNodeCount` ở danh sách course. Mỗi lần backend đổi DTO mà frontend không cập nhật
là một lỗi tiềm ẩn chỉ lộ khi chạy thật.

**Bài tập tự làm.** Chọn một màn hình (vd AI settings), mở DevTools tab Network, xem JSON
response thật và đối chiếu từng field với type trong `frontend/src/api/client.ts`.
Có field nào backend trả mà frontend không dùng, hoặc ngược lại không?

---

## 14. Quốc tế hóa (i18n) & bản địa hóa (l10n)

**Khái niệm.** i18n (internationalization) là việc thiết kế code để hỗ trợ nhiều ngôn ngữ;
l10n (localization) là bản dịch cụ thể cho từng ngôn ngữ/vùng. Nguyên tắc cốt lõi: **không
hard-code chuỗi giao diện trong component**. Mọi chữ hiển thị nằm trong file ngôn ngữ theo
key có namespace (`dashboard.title`, `upload.button`), component chỉ gọi `t('dashboard.title')`.
Chuỗi có biến dùng placeholder (`"Còn {{count}} tim"`) thay vì nối chuỗi, vì thứ tự từ mỗi
ngôn ngữ khác nhau. Ngày tháng, số, tiền tệ format theo locale (`Intl.DateTimeFormat`,
`Intl.NumberFormat`) chứ không tự ghép `dd/MM/yyyy`.

**Vì sao doanh nghiệp làm vậy.** Thêm ngôn ngữ mới chỉ là thêm file dịch, không sửa code;
đội dịch thuật làm việc trên file key mà không cần đọc code; và tránh cảnh giao diện trộn
hai ngôn ngữ — dấu hiệu điển hình của sản phẩm làm vội. Backend cũng không trả câu chữ lỗi
cố định một ngôn ngữ: API trả **mã lỗi ổn định** (`code: "INGESTION_RATE_LIMIT"`) kèm
message mặc định, frontend tự dịch theo ngôn ngữ người dùng đang chọn. Mã lỗi là một phần
của API contract (mục 13): đổi message thì thoải mái, đổi code là breaking change.

**Ví dụ trong EduPath AI.** Trước i18n, giao diện trộn Anh/Việt trong cùng màn hình (tiêu đề
"Learning path", nút "Ôn ngay") vì mỗi màn hình Stitch một kiểu. Nay dùng `react-i18next`:
file `frontend/src/i18n/locales/vi.json` + `en.json`, nút chuyển VI/EN trên topbar và màn
hình đăng nhập, lựa chọn lưu `localStorage`, mặc định theo ngôn ngữ trình duyệt. Lỗi API
backend trả thêm field `code`, frontend map sang `errors.<code>` để dịch. Giới hạn có chủ
đích: **không dịch nội dung do AI sinh** (câu hỏi, summary, tên chương) — đó là nội dung
học của người dùng, dịch máy sẽ làm sai lệch kiến thức; muốn học bằng ngôn ngữ khác thì
upload tài liệu ngôn ngữ đó.

**Bài tập tự làm.** (1) Thêm một key mới `dashboard.greeting` vào cả `vi.json` và
`en.json` với placeholder `{{name}}`, dùng trong Dashboard. (2) Cố tình xóa key đó khỏi
`en.json`, chuyển sang tiếng Anh và quan sát fallback. (3) Mở DevTools, gây một lỗi API
(vd sai mật khẩu), xem field `code` trong response và tìm key dịch tương ứng.

---

## Lộ trình tự học tiếp theo

1. **Ngắn hạn (trong đồ án này):** làm hết các bài tập trên; tự chạy smoke test sau mỗi merge.
2. **Trung hạn:** viết integration test đầu tiên với Testcontainers (PostgreSQL thật),
   thêm CI trên GitHub Actions chạy `mvn test` + `npm run build` cho mỗi PR.
3. **Dài hạn:** OpenAPI codegen cho contract FE–BE, structured logging + correlation ID,
   healthcheck/readiness cho từng service, và triển khai thử lên một VPS với HTTPS.

> Nguyên tắc xuyên suốt: mỗi khái niệm ở trên đều xuất hiện trong EduPath AI vì một lỗi thật
> hoặc một nhu cầu thật — không phải lý thuyết suông. Học bằng cách lần theo dấu vết của
> chính dự án mình là cách nhớ lâu nhất.
