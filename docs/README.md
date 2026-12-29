# EduPath AI — tài liệu thiết kế

Tài liệu trong thư mục này mô tả kiến trúc, schema và các luồng chức năng của EduPath AI. Cần phân biệt phần **đã triển khai trong code hiện tại** với phần **thiết kế cho các gói tiếp theo**: Gói 1 hiện có nền tảng backend, JWT, cấu hình AI theo user và MinIO storage; các luồng Course, ingestion/SSE và Learning Engine chưa có REST API.

## Tài liệu

### Database

- [ERD — schema Flyway V1](database/erd.mmd): các bảng, kiểu dữ liệu, khóa và quan hệ khai báo trong `V1__init_schema.sql`.
- [Lịch sử migration](database/migration-history.md): migration hiện có, mục đích bảng, ràng buộc và quy ước cho migration mới.

### Sơ đồ

- [Use Case](diagrams/use-case.puml): phạm vi chức năng EduPath AI, bao gồm các chức năng đích và trạng thái triển khai.
- [Sequence — ingestion](diagrams/sequence-ingestion.puml): luồng ingestion bất đồng bộ dự kiến cho Gói 2; chưa phải luồng đang chạy.

### API

- [REST API specification](architecture/api-specification.md): endpoint đã có, payload mẫu, bảo vệ JWT và các chức năng API chưa triển khai.

## Vị trí nguồn triển khai

- Flyway migration: `backend/src/main/resources/db/migration/`
- Backend Spring Boot: `backend/src/main/java/com/duy/edupath/`
- Cấu hình hạ tầng: `docker-compose.yml`, `.env.example`
- Khởi chạy và kiểm thử: [README ở thư mục gốc](../README.md)

Khi tài liệu và code có khác biệt, migration/controller/DTO hiện hành là nguồn chuẩn cho trạng thái triển khai. Cập nhật ERD và API spec cùng lúc khi thay schema hoặc endpoint.
