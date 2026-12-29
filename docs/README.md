# EduPath AI — tài liệu thiết kế

Tài liệu trong thư mục này mô tả kiến trúc, schema và các luồng chức năng của EduPath AI. Gói 1 cung cấp nền tảng backend, JWT, cấu hình AI theo user và MinIO storage. Ingestion bất đồng bộ (upload, parsing, sinh skill tree và SSE) đã được triển khai; Course/Skill Tree API độc lập và Learning Engine vẫn thuộc các gói tiếp theo.

## Tài liệu

### Database

- [ERD — schema Flyway V1](database/erd.mmd): các bảng, kiểu dữ liệu, khóa và quan hệ khai báo trong `V1__init_schema.sql`.
- [Lịch sử migration](database/migration-history.md): migration hiện có, mục đích bảng, ràng buộc và quy ước cho migration mới.

### Sơ đồ

- [Use Case](diagrams/use-case.puml): phạm vi chức năng EduPath AI, bao gồm các chức năng đích và trạng thái triển khai.
- [Sequence — ingestion](diagrams/sequence-ingestion.puml): luồng upload, parsing, sinh skill tree và SSE đã triển khai.

### API

- [REST API specification](architecture/api-specification.md): endpoint đã có, payload mẫu, bảo vệ JWT và các chức năng API chưa triển khai.

## Vị trí nguồn triển khai

- Flyway migration: `backend/src/main/resources/db/migration/`
- Backend Spring Boot: `backend/src/main/java/com/duy/edupath/`
- Cấu hình hạ tầng: `docker-compose.yml`, `.env.example`
- Khởi chạy và kiểm thử: [README ở thư mục gốc](../README.md)

Khi tài liệu và code có khác biệt, migration/controller/DTO hiện hành là nguồn chuẩn cho trạng thái triển khai. Cập nhật ERD và API spec cùng lúc khi thay schema hoặc endpoint.
