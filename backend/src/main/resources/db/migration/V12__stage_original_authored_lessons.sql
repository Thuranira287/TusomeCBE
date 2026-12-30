CREATE TABLE authored_curriculum_lessons (
    lesson_id VARCHAR(120) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    grade VARCHAR(2) NOT NULL CHECK (grade IN ('1','2','3','4','5','6','7','8','9','10','11','12')),
    learning_area VARCHAR(100) NOT NULL,
    topic VARCHAR(160) NOT NULL,
    content_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW'
        CHECK (status IN ('PENDING_REVIEW','APPROVED','REJECTED','REVOKED')),
    is_published BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_by UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    submitted_at BIGINT NOT NULL,
    reviewed_by UUID REFERENCES users(user_id) ON DELETE RESTRICT,
    reviewed_at BIGINT,
    review_notes VARCHAR(2000) NOT NULL DEFAULT '',
    PRIMARY KEY (lesson_id, content_hash),
    CHECK (content_hash ~ '^[0-9a-f]{64}$'),
    CHECK (NOT is_published OR status = 'APPROVED'),
    CHECK (
        (status = 'PENDING_REVIEW' AND reviewed_by IS NULL AND reviewed_at IS NULL AND is_published = FALSE)
        OR
        (status IN ('APPROVED','REJECTED','REVOKED') AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL)
    )
);

CREATE UNIQUE INDEX idx_authored_curriculum_one_published_version
    ON authored_curriculum_lessons (lesson_id)
    WHERE is_published = TRUE;

CREATE INDEX idx_authored_curriculum_review_queue
    ON authored_curriculum_lessons (submitted_at)
    WHERE status = 'PENDING_REVIEW';

CREATE INDEX idx_authored_curriculum_grade_subject
    ON authored_curriculum_lessons (grade, learning_area, status);
