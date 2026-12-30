ALTER TABLE users
    ADD COLUMN ingestion_ai_provider VARCHAR(30) NOT NULL DEFAULT 'OPENAI_COMPATIBLE',
    ADD COLUMN ingestion_ai_base_url VARCHAR(255),
    ADD COLUMN ingestion_ai_api_key VARCHAR(512),
    ADD COLUMN ingestion_ai_model VARCHAR(100),
    ADD COLUMN ingestion_vision_model VARCHAR(100);
