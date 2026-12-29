# EduPath AI — API specification

Base path: `/api/v1`. Các endpoint dưới đây phản ánh controller và DTO hiện có trong backend. Chức năng ingestion, course/skill tree và learning được thiết kế nhưng **chưa có endpoint triển khai**.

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

Validation: email hợp lệ, tối đa 255 ký tự; mật khẩu 8–72 ký tự; `fullName` bắt buộc, tối đa 150 ký tự.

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
  "hasCloudApiKey": false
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
  "clearCloudApiKey": false
}
```

`cloudBaseUrl` phải là URL HTTP(S); khi chọn `OPENAI_COMPATIBLE` phải có base URL, model và API key đã cấu hình. Khóa được mã hóa AES-GCM trước khi ghi vào `users.cloud_api_key`; response chỉ trả cờ `hasCloudApiKey`.

Để xóa khóa đã lưu, gửi `clearCloudApiKey: true`. Nếu đồng thời chọn `OPENAI_COMPATIBLE`, request bị từ chối vì provider yêu cầu API key.

Response `200` có cùng shape với `GET /users/me/ai-settings`. Dữ liệu không hợp lệ trả `400 Bad Request`.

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

Các đường dẫn sau chỉ là phạm vi dự kiến, không phải endpoint đang chạy:

- Course/Skill Tree: CRUD course, đọc skill tree, `PATCH /courses/{courseId}/skill-tree/reorder`.
- Documents: upload file, truy vấn tiến độ, `GET /documents/{docId}/stream` (SSE).
- Learning: bắt đầu phiên, gửi câu trả lời, Feynman grading và hoàn tất phiên/SM-2.

MinIO storage và `DynamicAiClientFactory` hiện là thành phần backend; chưa có REST controller upload tài liệu hoặc endpoint gọi model trực tiếp.
