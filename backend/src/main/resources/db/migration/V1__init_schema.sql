CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    preferred_ai_provider VARCHAR(30) NOT NULL DEFAULT 'OLLAMA',
    ollama_model VARCHAR(100) NOT NULL DEFAULT 'qwen3:8b',
    cloud_base_url VARCHAR(255),
    cloud_api_key VARCHAR(512),
    cloud_model VARCHAR(100) DEFAULT 'gemini-2.5-flash',
    current_streak INT NOT NULL DEFAULT 0,
    total_xp INT NOT NULL DEFAULT 0,
    last_study_date DATE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE courses (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    course_code VARCHAR(50),
    description TEXT,
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX courses_owner_id_idx ON courses(owner_id);

CREATE TABLE units (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    course_id UUID NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    order_index INT NOT NULL,
    UNIQUE(course_id, order_index)
);

CREATE TABLE documents (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    course_id UUID NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    target_unit_id UUID REFERENCES units(id) ON DELETE SET NULL,
    ingestion_mode VARCHAR(30) NOT NULL DEFAULT 'APPEND_NEW_UNITS',
    file_name VARCHAR(255) NOT NULL,
    file_url VARCHAR(500) NOT NULL,
    file_type VARCHAR(30) NOT NULL,
    parse_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    error_message TEXT,
    extracted_markdown TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX documents_course_id_idx ON documents(course_id);

CREATE TABLE lesson_nodes (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    unit_id UUID NOT NULL REFERENCES units(id) ON DELETE CASCADE,
    prerequisite_node_id UUID REFERENCES lesson_nodes(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    summary_markdown TEXT NOT NULL,
    order_index INT NOT NULL,
    is_boss_node BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE(unit_id, order_index)
);
CREATE INDEX lesson_nodes_unit_id_idx ON lesson_nodes(unit_id);

CREATE TABLE questions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    node_id UUID NOT NULL REFERENCES lesson_nodes(id) ON DELETE CASCADE,
    question_type VARCHAR(30) NOT NULL,
    difficulty_level INT NOT NULL DEFAULT 1,
    prompt_markdown TEXT NOT NULL,
    options_json JSONB,
    correct_answer TEXT NOT NULL,
    explanation_markdown TEXT
);
CREATE INDEX questions_node_id_idx ON questions(node_id);

CREATE TABLE user_node_progress (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    node_id UUID NOT NULL REFERENCES lesson_nodes(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'LOCKED',
    mastery_level INT NOT NULL DEFAULT 0,
    ease_factor FLOAT NOT NULL DEFAULT 2.5,
    interval_days INT NOT NULL DEFAULT 0,
    repetitions INT NOT NULL DEFAULT 0,
    next_review_at TIMESTAMP WITH TIME ZONE,
    UNIQUE(user_id, node_id)
);

CREATE TABLE learning_sessions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    node_id UUID NOT NULL REFERENCES lesson_nodes(id) ON DELETE CASCADE,
    hearts_remaining INT NOT NULL DEFAULT 5,
    xp_earned INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    started_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX learning_sessions_user_node_idx ON learning_sessions(user_id, node_id);

CREATE TABLE user_question_attempts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id UUID NOT NULL REFERENCES learning_sessions(id) ON DELETE CASCADE,
    question_id UUID NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    user_response TEXT NOT NULL,
    is_passed BOOLEAN NOT NULL,
    ai_feedback_correct TEXT,
    ai_feedback_missing TEXT,
    attempted_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX user_question_attempts_session_idx ON user_question_attempts(session_id);
