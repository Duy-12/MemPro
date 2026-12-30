# EduPath AI — API specification

Base path: `/api/v1`. Các endpoint dưới đây phản ánh controller và DTO hiện có trong backend. Tính năng quản lý course/skill tree và learning engine chưa có endpoint; ingestion tài liệu đã được triển khai.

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
  "createdAt": "2025-03-08T10:15:30Z"
}
```

`status` là `PENDING`, `PROCESSING`, `COMPLETED` hoặc `FAILED`. Khi thất bại, `errorMessage` chứa thông báo an toàn để người dùng kiểm tra tài liệu/cấu hình và upload lại; không trả nội dung lỗi thô từ nhà cung cấp AI hoặc storage.

### `GET /documents/{documentId}/stream`

Yêu cầu Bearer JWT; chỉ chủ sở hữu course chứa tài liệu mới được subscribe. Response dùng `text/event-stream`; event data là JSON:

```text
event: progress
data: {"documentId":"39a41b43-2eb2-4f78-9a08-7f01d9447740","status":"PROCESSING","progress":45,"message":"Generating the Skill Tree."}
```

Event chưa kết thúc có tên `progress`; event kết thúc có tên `completed` hoặc `failed`, tiến độ `100`, sau đó stream đóng. Subscriber mới nhận trạng thái gần nhất trong worker hoặc trạng thái persisted nếu xử lý đã kết thúc/chưa phát sự kiện. SSE giữ kết nối tối đa 30 phút. Do `EventSource` trình duyệt không hỗ trợ header tùy chỉnh, client cần dùng fetch streaming hoặc cơ chế tương đương để gửi JWT; không đưa access token vào URL.

## Error responses

Các lỗi nghiệp vụ được trả theo `ProblemDetail` của Spring:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "An account with this email already exists."
}
```

Validation lỗi trả `400`; thông tin đăng nhập sai trả `401`; email trùng trả `409`. Request không có JWT hợp lệ tới endpoint bảo vệ trả `401`.

## Chưa triển khai

- Course/Skill Tree: CRUD course, đọc skill tree và `PATCH /courses/{courseId}/skill-tree/reorder`.
- Learning: bắt đầu phiên, gửi câu trả lời, Feynman grading và hoàn tất phiên/SM-2.
