# AGENTS.md — QUY TẮC BẮT BUỘC CHO MỌI AI AGENT

> **LƯU Ý QUAN TRỌNG:** Mọi AI model / Coding Agent khi tham gia vào dự án **EduPath AI (MemPro)** đều **BẮT BUỘC** phải đọc kỹ file này và file `docs/PROGRESS_LOG.md` trước khi thực hiện bất kỳ thay đổi mã nguồn nào.

---
"Quy tắc tiết kiệm Token" bắt buộc dùng diff/patch khi sửa file cũ, không xuất lại toàn bộ file lớn, và chia nhỏ tác vụ gọi Spring AI theo từng chunk/node thay vì gửi toàn bộ tài liệu một lần.

## 1. QUY TRÌNH LÀM VIỆC & GHI NHẬN TIẾN ĐỘ (BẮT BUỘC TUÂN THỦ)

1. **Đọc ngữ cảnh trước khi hành động:**
   - Luôn đọc `docs/PROGRESS_LOG.md` đầu tiên để biết dự án đang ở Gói (Sprint) nào, tính năng nào đã hoàn thành, và tránh làm trùng lặp hoặc phá vỡ code đã được duyệt.
   - Tham chiếu `docs/database/erd.mmd` và `docs/architecture/api-specification.md` trước khi sửa đổi DB hoặc API.
2. **Cơ chế Phê duyệt & Ghi Log (`docs/PROGRESS_LOG.md`):**
   - Sau khi hoàn thành một tính năng, sửa lỗi hoặc thay đổi cấu trúc, hãy báo cáo rõ ràng các file đã sửa và hướng dẫn người dùng (Duy) kiểm thử.
   - **CHỈ KHI NGƯỜI DÙNG XÁC NHẬN ĐÃ DUYỆT / CHẠY OK**, bạn mới được phép ghi mục mới vào `docs/PROGRESS_LOG.md` theo đúng mẫu chuẩn ở cuối file log (ghi rõ: Ngày giờ, Model AI thực hiện, Tóm tắt thay đổi, Danh sách file ảnh hưởng, và Trạng thái đã duyệt).
   - Không tự ý đánh dấu `[APPROVED]` nếu người dùng chưa phản hồi đồng ý.
3. **Chất lượng Code:**
   - Không để lại `// TODO` giả cho các luồng nghiệp vụ cốt lõi.
   - Mọi thay đổi Schema Database bắt buộc phải tạo file Flyway migration mới (`V2__...sql`, `V3__...sql`) trong `backend/src/main/resources/db/migration/` và cập nhật lại `docs/database/migration-history.md` cùng `docs/database/erd.mmd`.

---

## 2. KIẾN TRÚC & TECH STACK CỐ ĐỊNH (KHÔNG TỰ Ý THAY ĐỔI)

- **Dự án:** EduPath AI — Hệ thống ôn tập kiến thức đại học từ tài liệu upload, dựng lộ trình học kiểu Duolingo (Skill Tree) kết hợp Active Recall, Spaced Repetition (SM-2) và Feynman Mode.
- **Backend:** Java 21, Spring Boot, Spring AI (`ChatClient` + Structured Output), Spring Data JPA, Spring Security (JWT), Flyway, Lombok.
- **AI Routing (Spring AI):**
  - Mặc định chạy Local LLM qua **Ollama** (`http://host.docker.internal:11434`) với model **`qwen3:8b`**.
  - Hỗ trợ chuyển đổi nóng sang **Cloud API (OpenAI-compatible endpoint: Gemini Flash / DeepSeek / OpenAI)** qua cấu hình của User.
- **Document Parsing (Hybrid Smart Parsing):**
  - Dùng Apache Tika / PDFBox bóc text nhanh; chỉ trang PDF nào phát hiện có hình ảnh (`PDImageXObject`) hoặc lỗi ký tự toán học mới render PNG gửi Vision LLM xuất sang **Markdown + LaTeX (`$...$`, `$$...$$`)**.
- **Storage & Database:** PostgreSQL 16 + MinIO (dùng image `pgsty/minio:latest` trong `docker-compose.yml` do `quay.io/minio/minio` đã khóa anonymous pull).
- **Frontend:** React + TypeScript + Vite + Tailwind CSS + KaTeX (`react-markdown`, `remark-math`, `rehype-katex`) + Drag & Drop (`@dnd-kit`).

---

## 3. CÁC QUY TẮC NGHIỆP VỤ BẤT BIẾN

1. **Skill Tree (Duolingo Map):** `Course` -> `Unit` -> `LessonNode` (nút cuối mỗi Unit có `is_boss_node = true`). Mở khóa tuần tự qua `prerequisite_node_id`. Hỗ trợ kéo thả đổi thứ tự Unit & Node (`PATCH /api/v1/courses/{courseId}/skill-tree/reorder`).
2. **Upload Bổ Sung Tài Liệu:** Hỗ trợ 2 chế độ: `APPEND_NEW_UNITS` (thêm chương mới nối tiếp) và `MERGE_INTO_UNIT` (gắn vào `target_unit_id` có sẵn). Xử lý `@Async` và đẩy tiến độ qua **SSE**.
3. **4 Loại Câu Hỏi & 3 Cấp Độ:** `FLASHCARD`, `MCQ`, `CLOZE`, `FEYNMAN_SHORT` chia theo `difficulty_level` 1, 2, 3.
4. **Cơ chế 5 Trái Tim (Hearts):** Mỗi phiên học có 5 tim. Sai trừ 1 tim. Hết tim (`hearts_remaining == 0`) -> `FAILED_OUT_OF_HEARTS`, bắt buộc hiển thị `summary_markdown` của nút đó để đọc lại trước khi thi lại.
5. **Chấm Điểm Feynman Mode:** Ngưỡng qua câu là **>= 75% ý chính = Đạt** (`is_passed = true`). AI bắt buộc trả về 2 phần tách biệt: `ai_feedback_correct` (ý hiểu đúng) và `ai_feedback_missing` (ý cốt lõi thiếu/nhầm).
6. **Lặp Lại Ngắt Quãng (SM-2) & Nút Nứt:** Khi quá hạn `next_review_at`, nút hiển thị trạng thái `isCracked = true` trên bản đồ để nhắc ôn tập hàn gắn.