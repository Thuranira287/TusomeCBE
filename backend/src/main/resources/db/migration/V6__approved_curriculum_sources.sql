CREATE TABLE approved_curriculum_sources (
    source_id UUID PRIMARY KEY,
    source_url VARCHAR(2048) NOT NULL,
    source_title VARCHAR(500) NOT NULL,
    source_sha256 CHAR(64) NOT NULL,
    publisher VARCHAR(255) NOT NULL,
    grade VARCHAR(10) NOT NULL,
    learning_area VARCHAR(150) NOT NULL,
    rights_evidence_reference TEXT NOT NULL,
    submitted_by UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    submitted_at BIGINT NOT NULL,
    approved_by UUID REFERENCES users(user_id) ON DELETE RESTRICT,
    approved_at BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_curriculum_source_sha256 CHECK (source_sha256 ~ '^[0-9a-fA-F]{64}$'),
    CONSTRAINT chk_curriculum_source_publisher CHECK (publisher = 'Kenya Institute of Curriculum Development (KICD)'),
    CONSTRAINT chk_curriculum_source_second_reviewer CHECK (approved_by IS NULL OR approved_by <> submitted_by),
    CONSTRAINT uq_curriculum_source_scope UNIQUE (source_url, source_sha256, grade, learning_area)
);

CREATE INDEX idx_curriculum_sources_approval ON approved_curriculum_sources (active, approved_at);
