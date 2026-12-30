# Lịch sử database migration

Flyway tự động chạy migration ở `backend/src/main/resources/db/migration/`. File SQL thực thi phải đặt tại thư mục này; tài liệu ở `docs/database/` chỉ ghi nhận và mô tả schema, không được Flyway thực thi.

## Các migration

### V1 — `V1__init_schema.sql`

Khởi tạo schema nền tảng đa người dùng cho EduPath AI. Migration bật PostgreSQL extension `uuid-ossp` để cung cấp `uuid_generate_v4()` và tạo các bảng:

| Bảng | Mục đích |
| --- | --- |
| `users` | Tài khoản, hash mật khẩu, cấu hình AI cá nhân, streak, XP và ngày học gần nhất. |
| `courses` | Môn học do user sở hữu, có mã môn, mô tả và cờ công khai. |
| `units` | Chặng/chương thuộc môn học, có thứ tự trong course. |
| `documents` | Tài liệu nguồn, chế độ ingestion, trạng thái parse và nội dung Markdown đã trích xuất. |
| `lesson_nodes` | Nút bài học trong Unit, summary Markdown, thứ tự, nút boss và prerequisite tùy chọn. |
| `questions` | Câu hỏi gắn với Lesson Node, loại, độ khó, đáp án, lựa chọn JSONB và giải thích. |
| `user_node_progress` | Trạng thái/mastery và các trường SM-2 của từng user trên từng node. |
| `learning_sessions` | Phiên học, số tim, XP nhận được, trạng thái và thời điểm bắt đầu/kết thúc. |
| `user_question_attempts` | Câu trả lời của user trong phiên, kết quả và hai phần phản hồi AI cho Feynman. |

### Khóa ngoại và ràng buộc quan trọng

- Các khóa chính là `UUID`, mặc định sinh bằng `uuid_generate_v4()`.
- Xóa user sẽ cascade tới course, tiến độ và phiên học của user.
- Xóa course cascade tới Unit và Document; xóa Unit cascade tới Lesson Node.
- `documents.target_unit_id` và `lesson_nodes.prerequisite_node_id` dùng `ON DELETE SET NULL`.
- Xóa Lesson Node cascade tới Question, progress và session liên quan.
- Xóa Learning Session cascade tới `user_question_attempts`.
- `courses.owner_id` có index; các quan hệ truy vấn thường xuyên khác được index như khai báo trong V1.
- `units` có `UNIQUE(course_id, order_index)`; `lesson_nodes` có `UNIQUE(unit_id, order_index)`.
- `user_node_progress` có `UNIQUE(user_id, node_id)`, bảo đảm một bản ghi tiến độ cho mỗi cặp user/node.
- `documents` tham chiếu Unit tùy chọn; `questions.options_json` dùng kiểu PostgreSQL `JSONB`.
- Default quan trọng gồm provider `OLLAMA`, model local `qwen3:8b`, chế độ ingest `APPEND_NEW_UNITS`, parse status `PENDING`, progress status `LOCKED`, 5 tim cho session và `ACTIVE` cho trạng thái session.
- `users.cloud_api_key` có độ dài 512 để lưu ciphertext AES-GCM; API settings chỉ trả cờ `hasCloudApiKey`, không trả khóa đã lưu.

### V2 — `V2__split_ai_model_configs.sql`

Tách biệt cấu hình AI cho tác vụ ôn tập nhẹ (Study/Feynman) và tác vụ quét tài liệu/dựng lộ trình (Ingestion/Vision) trên bảng `users`:

- Thêm `ingestion_ai_provider VARCHAR(30) NOT NULL DEFAULT 'OPENAI_COMPATIBLE'` (mặc định dùng Cloud OpenAI-compatible như Gemini Flash; chuyển sang `OLLAMA` cho chế độ offline 100%).
- Thêm `ingestion_ai_base_url VARCHAR(255)` (nullable; fallback về cấu hình `INGESTION_AI_BASE_URL` phía server hoặc `cloud_base_url` cũ).
- Thêm `ingestion_ai_api_key VARCHAR(512)` (nullable; lưu ciphertext AES-GCM, API chỉ trả cờ `hasIngestionAiApiKey`).
- Thêm `ingestion_ai_model VARCHAR(100)` (nullable; fallback về `INGESTION_AI_MODEL` mặc định `gemini-2.5-flash`).
- Thêm `ingestion_vision_model VARCHAR(100)` (nullable; model Ollama Vision khi chạy offline 100%, fallback về `APP_VISION_MODEL` mặc định `qwen2.5vl:7b`).

## Quy tắc thêm migration

1. Tạo file mới đúng vị trí: `backend/src/main/resources/db/migration/V2__<mo_ta_ngan>.sql` (tiếp tục tăng version theo thứ tự Flyway).
2. Dùng tên version tăng dần và mô tả `snake_case`, ví dụ `V2__add_document_processing_metadata.sql`.
3. Viết migration theo hướng tiến về trước, có thể chạy lặp lại chỉ khi phù hợp với quy tắc Flyway; tránh sửa migration đã được áp dụng ở môi trường dùng chung.
4. Với thay đổi phá vỡ tương thích, dùng migration nhiều bước (thêm cấu trúc mới, chuyển dữ liệu, rồi mới loại bỏ cấu trúc cũ) thay vì xóa/đổi cột trực tiếp.
5. Cập nhật ERD này và các entity/repository liên quan cùng một thay đổi; thêm index/ràng buộc phù hợp với truy vấn và quy tắc nghiệp vụ.
6. Kiểm thử migration trên PostgreSQL 16 bằng Flyway trước khi phát hành. Không đặt file SQL migration mới trong `docs/`.
