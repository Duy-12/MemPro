# EduPath AI — API specification

Base path: `/api/v1`. Các endpoint dưới đây phản ánh controller và DTO hiện có trong backend, gồm quản lý course/skill tree, learning engine và ingestion tài liệu.

## Xác thực

- Các route đăng ký, đăng nhập và health công khai.
- Route còn lại yêu cầu JWT dạng Bearer trong header:

  ```http
  Authorization: Bearer <accessToken>
  ```

- Token HS256 có email làm `sub`, claim `userId`, thời điểm phát hành và hết hạn. Thời hạn mặc định là 24 giờ (`APP_JWT_EXPIRATION`).
- Không có refresh token hoặc endpoint logout/revoke phía server trong bản hiện tại.

## Endpoints đã triển khai

| Method | Endpoint | JWT | Mô tả |
| --- | --- | --- | --- |
| `GET` | `/health` | Không | Health check, trả `{"status":"UP"}`. |
| `POST` | `/auth/register` | Không | Tạo tài khoản và trả access token. |
| `POST` | `/auth/login` | Không | Đăng nhập và trả access token. |
| `GET` | `/auth/me` | Có | Trả email từ principal của JWT. |
| `GET` | `/users/me/ai-settings` | Có | Đọc cấu hình AI của user hiện tại; không trả API key. |
| `PUT` | `/users/me/ai-settings` | Có | Cập nhật cấu hình provider/model/API key của user hiện tại. |
| `POST` | `/courses/{courseId}/documents` | Có | Upload tài liệu và bắt đầu xử lý bất đồng bộ. |
| `GET` | `/documents/{documentId}` | Có | Lấy trạng thái xử lý tài liệu thuộc sở hữu của user. |
| `GET` | `/documents/{documentId}/stream` | Có | Nhận tiến độ ingestion qua Server-Sent Events. |
| `GET` | `/courses` | Có | Liệt kê course của user kèm thống kê node hoàn thành/nứt. |
| `POST` | `/courses` | Có | Tạo course mới. |
| `PUT` | `/courses/{courseId}` | Có | Cập nhật course thuộc sở hữu của user. |
| `DELETE` | `/courses/{courseId}` | Có | Xóa course thuộc sở hữu của user (cascade unit/node/câu hỏi/tiến độ). |
| `GET` | `/courses/{courseId}/skill-tree` | Có | Đọc Skill Tree: Unit -> LessonNode kèm trạng thái khóa/hoàn thành/nứt. |
| `PATCH` | `/courses/{courseId}/skill-tree/reorder` | Có | Kéo thả đổi thứ tự Unit/Node; backend dựng lại chuỗi prerequisite và boss node. |
| `POST` | `/nodes/{nodeId}/sessions` | Có | Bắt đầu (hoặc tiếp tục phiên đang dở) phiên học 5 tim cho một node đã mở khóa. |
| `GET` | `/sessions/{sessionId}` | Có | Đọc lại phiên học thuộc sở hữu của user. |
| `POST` | `/sessions/{sessionId}/attempts` | Có | Gửi câu trả lời; sai trừ 1 tim, hết tim trả `summaryMarkdown`. |
| `POST` | `/sessions/{sessionId}/complete` | Có | Hoàn tất phiên khi đã pass toàn bộ câu hỏi; cộng XP, cập nhật SM-2, mở node kế tiếp. |

### `GET /health`

Response `200`:

```json
{
  "status": "UP"
}
```

### `POST /auth/register`

Request:

```json
{
  "email": "student@example.com",
  "password": "a-secure-password",
  "fullName": "Nguyen An"
}
```

Validation: email hợp lệ, tối đa 255 ký tự; mật khẩu 8–72 ký tự và tối đa 72 byte UTF-8 (giới hạn BCrypt); `fullName` bắt buộc, tối đa 150 ký tự.

Response `200`:

```json
{
  "accessToken": "<signed-jwt>",
  "tokenType": "Bearer",
  "email": "student@example.com"
}
```

Email được trim và chuyển lowercase trước khi lưu. Email đã tồn tại trả `409 Conflict`.

### `POST /auth/login`

Request:

```json
{
  "email": "student@example.com",
  "password": "a-secure-password"
}
```

Response `200` có cùng shape với đăng ký. Sai email hoặc mật khẩu trả `401 Unauthorized`.

### `GET /auth/me`

Yêu cầu Bearer JWT.

Response `200`:

```json
{
  "email": "student@example.com"
}
```

### `GET /users/me/ai-settings`

Yêu cầu Bearer JWT.

Response `200`:

```json
{
  "preferredAiProvider": "OLLAMA",
  "ollamaModel": "qwen3:8b",
  "cloudBaseUrl": null,
  "cloudModel": "gemini-2.5-flash",
  "hasCloudApiKey": false,
  "ingestionAiProvider": "OPENAI_COMPATIBLE",
  "ingestionAiBaseUrl": null,
  "ingestionAiModel": null,
  "ingestionVisionModel": null,
  "hasIngestionAiApiKey": false
}
```

`preferredAiProvider` nhận `OLLAMA` hoặc `OPENAI_COMPATIBLE`. `cloudApiKey` không bao giờ được trả trong response.

### `PUT /users/me/ai-settings`

Yêu cầu Bearer JWT. Các trường tùy chọn bị bỏ qua sẽ giữ cấu hình đã lưu; trường API key không có trong body giữ khóa cũ.

Request mẫu để cấu hình OpenAI-compatible endpoint:

```json
{
  "preferredAiProvider": "OPENAI_COMPATIBLE",
  "ollamaModel": "qwen3:8b",
  "cloudBaseUrl": "https://api.example.com/v1",
  "cloudApiKey": "replace-with-your-secret",
  "cloudModel": "model-name",
  "clearCloudApiKey": false,
  "ingestionAiProvider": "OPENAI_COMPATIBLE",
  "ingestionAiBaseUrl": "https://generativelanguage.googleapis.com/v1beta/openai",
  "ingestionAiApiKey": "replace-with-your-ingestion-secret",
  "ingestionAiModel": "gemini-2.5-flash",
  "ingestionVisionModel": "qwen2.5vl:7b",
  "clearIngestionAiApiKey": false
}
```

`cloudBaseUrl` và `ingestionAiBaseUrl` phải là URL HTTP(S) công khai hợp lệ (chặn host nội bộ/private/loopback/metadata chống SSRF). Khi chọn `preferredAiProvider: OPENAI_COMPATIBLE` phải có base URL, model và API key đã cấu hình. Các trường `ingestionAi*` có thể để `null` để fallback về cấu hình môi trường phía server (`INGESTION_AI_BASE_URL`, `INGESTION_AI_API_KEY`, `INGESTION_AI_MODEL`, `APP_VISION_MODEL`), hoặc đặt `ingestionAiProvider: OLLAMA` để chạy offline 100% (`qwen3:8b` / `qwen2.5vl:7b`). Khóa được mã hóa AES-GCM trước khi ghi vào DB; response chỉ trả cờ `hasCloudApiKey` và `hasIngestionAiApiKey`.

Base URL có thể là origin (`https://api.example.com`, dùng `/v1/chat/completions`) hoặc API prefix (`https://api.example.com/v1`, `https://api.example.com/openai/v1beta`). Backend nối `/chat/completions` vào prefix đã cung cấp, không thêm `/v1` lần nữa.

Để xóa khóa đã lưu, gửi `clearCloudApiKey: true`. Nếu đồng thời chọn `OPENAI_COMPATIBLE`, request bị từ chối vì provider yêu cầu API key.

Response `200` có cùng shape với `GET /users/me/ai-settings`. Dữ liệu không hợp lệ trả `400 Bad Request`.

### `POST /courses/{courseId}/documents`

Yêu cầu Bearer JWT và `multipart/form-data`. Trường `file` là bắt buộc; `ingestionMode` mặc định là `APPEND_NEW_UNITS`. Các mode hợp lệ là `APPEND_NEW_UNITS` và `MERGE_INTO_UNIT`. Khi dùng `MERGE_INTO_UNIT`, phải truyền `targetUnitId` thuộc course được chỉ định; mode append không nhận `targetUnitId`.

Các định dạng được hỗ trợ: PDF, DOCX, PPTX, PNG, JPEG, BMP, GIF và TIFF. Kích thước upload tối đa mặc định là 25 MB. PDF mặc định giới hạn 500 trang; nội dung trích xuất tối đa 1.000.000 ký tự. Các giới hạn này có thể cấu hình trong backend.

Ví dụ request:

```http
POST /api/v1/courses/73fd5a27-36c7-45f8-92da-4507b912e921/documents?ingestionMode=MERGE_INTO_UNIT&targetUnitId=fb8336dc-bbb8-4a33-a732-c05c081ed038
Authorization: Bearer <accessToken>
Content-Type: multipart/form-data

file=@lecture-notes.pdf
```

Response `202 Accepted`:

```json
{
  "documentId": "39a41b43-2eb2-4f78-9a08-7f01d9447740",
  "status": "PENDING",
  "streamUrl": "/api/v1/documents/39a41b43-2eb2-4f78-9a08-7f01d9447740/stream"
}
```

API kiểm tra quyền sở hữu course và sự phù hợp của Unit trước khi lưu file vào MinIO. Worker bất đồng bộ trích xuất nội dung, tạo Skill Tree rồi lưu kết quả cùng trạng thái document. `APPEND_NEW_UNITS` thêm Unit tiếp nối; `MERGE_INTO_UNIT` thêm lesson node hoặc câu hỏi vào Unit đã chọn. Lỗi xác thực dữ liệu trả `400`, tài nguyên không tồn tại/không thuộc user trả `404`, file vượt giới hạn trả `413`.

Khi hàng đợi xử lý đầy, API trả `503 Service Unavailable` và đánh dấu tài liệu đã lưu là `FAILED`; tài liệu không bị giữ ở `PENDING` vô thời hạn.

### `GET /documents/{documentId}`

Yêu cầu Bearer JWT; chỉ chủ sở hữu course chứa tài liệu mới được truy cập.

Response `200`:

```json
{
  "documentId": "39a41b43-2eb2-4f78-9a08-7f01d9447740",
  "status": "PROCESSING",
  "fileName": "lecture-notes.pdf",
  "fileType": "pdf",
  "errorMessage": null,
  "errorCode": null,
  "createdAt": "2025-03-08T10:15:30Z"
}
```

`status` là `PENDING`, `PROCESSING`, `COMPLETED` hoặc `FAILED`. Khi thất bại, `errorMessage` chứa thông báo an toàn để người dùng kiểm tra tài liệu/cấu hình và upload lại; không trả nội dung lỗi thô từ nhà cung cấp AI hoặc storage. `errorMessage` được lưu kèm tiền tố mã lỗi dạng `[CODE] message` và `errorCode` là mã đó tách riêng (xem danh sách `INGESTION_*` ở mục Error responses) để frontend dịch thông báo theo ngôn ngữ hệ thống; tài liệu thất bại từ trước khi có mã lỗi có `errorCode: null`.

### `GET /documents/{documentId}/stream`

Yêu cầu Bearer JWT; chỉ chủ sở hữu course chứa tài liệu mới được subscribe. Response dùng `text/event-stream`; event data là JSON:

```text
event: progress
data: {"documentId":"39a41b43-2eb2-4f78-9a08-7f01d9447740","status":"PROCESSING","progress":45,"message":"Generating the Skill Tree.","errorCode":null}
```

Event chưa kết thúc có tên `progress`; event kết thúc có tên `completed` hoặc `failed`, tiến độ `100`, sau đó stream đóng. Subscriber mới nhận trạng thái gần nhất trong worker hoặc trạng thái persisted nếu xử lý đã kết thúc/chưa phát sự kiện. SSE giữ kết nối tối đa 30 phút. Do `EventSource` trình duyệt không hỗ trợ header tùy chỉnh, client cần dùng fetch streaming hoặc cơ chế tương đương để gửi JWT; không đưa access token vào URL.

### Course & Skill Tree

Mọi endpoint course chỉ thao tác trên course thuộc sở hữu của user trong JWT; course của user khác trả `404` như không tồn tại.

`POST /courses` (trả `201`) và `PUT /courses/{courseId}` nhận body:

```json
{
  "title": "Giải tích 1",
  "courseCode": "MATH101",
  "description": "Ôn tập cuối kỳ"
}
```

`title` bắt buộc, tối đa 200 ký tự; `courseCode` tối đa 50 ký tự. Response của `GET /courses`, `POST /courses`, `PUT /courses/{courseId}` là `CourseSummaryResponse`: `id`, `title`, `courseCode`, `description`, `isPublic`, `createdAt`, `unitCount`, `nodeCount`, `completedNodeCount`, `crackedNodeCount` (node đã hoàn thành nhưng quá `nextReviewAt`). `DELETE /courses/{courseId}` trả `204`.

`GET /courses/{courseId}/skill-tree` trả `courseId`, `title`, `courseCode`, `description` và `units[]`; mỗi unit có `id`, `title`, `description`, `orderIndex`, `nodes[]`; mỗi node có `id`, `unitId`, `prerequisiteNodeId`, `title`, `summaryMarkdown`, `orderIndex`, `isBossNode`, `status` (`LOCKED`/`UNLOCKED`/`COMPLETED` suy ra từ chuỗi prerequisite), `masteryLevel`, `isCracked`, `nextReviewAt`, `questionCount`.

`PATCH /courses/{courseId}/skill-tree/reorder` nhận toàn bộ cây theo thứ tự mới:

```json
{
  "units": [
    { "unitId": "<uuid>", "nodeIds": ["<uuid>", "<uuid>"] },
    { "unitId": "<uuid>", "nodeIds": ["<uuid>"] }
  ]
}
```

Payload phải chứa đúng mọi unit và node của course, không trùng lặp; node có thể chuyển sang unit khác. Backend gán lại `orderIndex`, đặt node cuối mỗi unit là boss (`isBossNode = true`) và nối chuỗi `prerequisiteNodeId` tuần tự xuyên suốt các unit theo thứ tự gửi lên, rồi trả Skill Tree mới. Payload thiếu/thừa/trùng trả `400`.

### Learning Engine

`POST /nodes/{nodeId}/sessions` (trả `201`) chỉ mở phiên khi node thuộc course của user và đã mở khóa (không có prerequisite, hoặc prerequisite đã `COMPLETED`, hoặc chính node đã hoàn thành để ôn lại); node đang khóa hoặc không có câu hỏi trả `400`, node của user khác trả `404`. Nếu đã có phiên `ACTIVE` cho node này, backend trả lại phiên đó thay vì tạo mới, để không reset số tim giữa chừng. Response gồm `sessionId`, `nodeId`, `courseId`, `nodeTitle`, `summaryMarkdown`, `isBossNode`, `heartsRemaining` (bắt đầu 5), `xpEarned`, `status` và `questions[]` (`id`, `questionType`, `difficultyLevel`, `promptMarkdown`, `optionsJson`, `flashcardBack` — chỉ FLASHCARD mới có mặt sau thẻ, các loại khác là `null` để không lộ đáp án). `GET /sessions/{sessionId}` trả cùng shape.

`POST /sessions/{sessionId}/attempts` nhận `{ "questionId": "<uuid>", "userResponse": "..." }`:

- `MCQ`/`CLOZE`: so khớp đáp án đúng sau khi trim, gộp khoảng trắng và hạ chữ thường.
- `FLASHCARD`: tự đánh giá, các token `REMEMBERED`/`PASS`/`YES`/`TRUE`/`CORRECT`/`OK` là đạt.
- `FEYNMAN_SHORT`: AI chấm theo thang 0–100, đạt khi **>= 75%** ý chính; response trả tách riêng `aiFeedbackCorrect` và `aiFeedbackMissing`.

Response gồm `attemptId`, `questionId`, `isPassed`, `heartsRemaining`, `xpEarned`, `sessionStatus`, `correctAnswer`, `explanationMarkdown`, `aiFeedbackCorrect`, `aiFeedbackMissing`, `summaryMarkdown`. Câu đúng lần đầu cộng `10 × difficultyLevel` XP. Câu sai trừ 1 tim, trừ khi câu đó đã pass trước đó trong cùng phiên (trả lời lại sai không trừ tim và không mất trạng thái đã pass). Khi tim về 0, phiên chuyển `FAILED_OUT_OF_HEARTS` và `summaryMarkdown` chứa tóm tắt của node để đọc lại trước khi mở phiên mới; gửi attempt/complete cho phiên không còn `ACTIVE` trả `400`.

`POST /sessions/{sessionId}/complete` chỉ thành công khi **toàn bộ câu hỏi trong node đã pass ít nhất một lần trong phiên**; chưa đủ trả `400`. Khi hoàn tất: cộng thêm 20 XP boss bonus nếu là boss node và đây là lần hoàn thành đầu tiên, cập nhật tổng XP/streak của user, mở khóa node kế tiếp (`unlockedNodeId`) và cập nhật SM-2 (`easeFactor`, `intervalDays`, `repetitions`, `masteryLevel`, `nextReviewAt`) — chỉ khi hoàn thành lần đầu hoặc đã tới hạn ôn tập (node nứt); hoàn thành lại trước hạn không đổi lịch SM-2 và không nhận lại boss bonus. Gọi complete lần hai trên phiên đã `COMPLETED` trả lại kết quả cũ, không cộng XP trùng. Response gồm `sessionId`, `sessionStatus`, `xpEarned`, `totalXp`, `currentStreak`, `heartsRemaining`, `masteryLevel`, `nextReviewAt`, `unlockedNodeId`.

## Error responses

Các lỗi API được trả theo `ProblemDetail` của Spring, kèm field `code` ổn định (machine-readable) để frontend dịch thông báo theo ngôn ngữ hệ thống thay vì khớp chuỗi `detail`. `detail` vẫn là thông báo đọc được như trước; `code` chỉ là field thêm vào, không thay đổi contract cũ:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "An account with this email already exists.",
  "code": "EMAIL_ALREADY_EXISTS"
}
```

| HTTP | `code` | Khi nào |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Dữ liệu không hợp lệ (validation, body không đọc được, lỗi nghiệp vụ 400 khác) |
| 401 | `INVALID_CREDENTIALS` | Đăng nhập sai email/mật khẩu |
| 401 | `UNAUTHORIZED` | Thiếu/hết hạn JWT khi gọi endpoint bảo vệ |
| 403 | `FORBIDDEN` | Đã xác thực nhưng không có quyền |
| 404 | `NOT_FOUND` | Tài nguyên không tồn tại hoặc không thuộc về user |
| 409 | `EMAIL_ALREADY_EXISTS` | Đăng ký với email đã có tài khoản |
| 409 | `CONFLICT` | Xung đột trạng thái khác |
| 413 | `PAYLOAD_TOO_LARGE` | File upload vượt giới hạn kích thước |
| 503 | `SERVICE_UNAVAILABLE` | Hàng đợi xử lý tài liệu đầy |
| 500 | `INTERNAL_ERROR` | Lỗi hệ thống không dự kiến (`detail` cố định, không lộ chi tiết nội bộ) |

Mã lỗi xử lý tài liệu (ingestion) không đi qua response lỗi HTTP mà nằm trong `errorCode` của `GET /documents/{documentId}` và event SSE `failed`, đồng thời là tiền tố `[CODE]` của `errorMessage`/`message`:

| `errorCode` | Nguyên nhân |
| --- | --- |
| `INGESTION_CONTENT_FILTER` | AI bị bộ lọc nội dung chặn (vd RECITATION) |
| `INGESTION_RATE_LIMIT` | AI bị giới hạn tần suất/quota (429) |
| `INGESTION_AUTH` | API key AI không hợp lệ/không có quyền (401/403) |
| `INGESTION_MODEL_NOT_FOUND` | Model AI cấu hình không tồn tại/không khả dụng |
| `INGESTION_CONNECTION` | Không kết nối được dịch vụ AI/Ollama |
| `INGESTION_UNREADABLE_FILE` | Không đọc được nội dung tài liệu |
| `INGESTION_TOO_LARGE` | Tài liệu vượt giới hạn xử lý (số trang/độ dài) |
| `INGESTION_QUEUE_FULL` | Hàng đợi xử lý đầy khi upload |
| `INGESTION_UNKNOWN` | Lỗi khác chưa phân loại được |

Validation lỗi trả `400`; thông tin đăng nhập sai trả `401`; email trùng trả `409`. Request không có JWT hợp lệ tới endpoint bảo vệ trả `401`.

## Chưa triển khai

- Endpoint quên mật khẩu/OTP (màn hình Stitch 13 mới có UI, chưa gọi API).
- Điểm % Feynman trong `AttemptResponse` (hiện chỉ có `isPassed` + feedback tách riêng).
