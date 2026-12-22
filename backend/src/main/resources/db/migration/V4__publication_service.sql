-- Backend Trusted Publication Service & Audit Schema

CREATE TABLE IF NOT EXISTS published_curriculum_units (
    unit_id VARCHAR(120) PRIMARY KEY,
    content_hash VARCHAR(64) NOT NULL,
    corpus_version VARCHAR(50) NOT NULL,
    publisher_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    publisher_email VARCHAR(255) NOT NULL,
    published_at BIGINT NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at BIGINT,
    revoke_reason TEXT
);

CREATE TABLE IF NOT EXISTS published_curriculum_audit (
    audit_id UUID PRIMARY KEY,
    unit_id VARCHAR(120) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    actor_email VARCHAR(255) NOT NULL,
    timestamp BIGINT NOT NULL,
    details TEXT
);

CREATE INDEX IF NOT EXISTS idx_published_units_hash ON published_curriculum_units (content_hash);
CREATE INDEX IF NOT EXISTS idx_published_units_revoked ON published_curriculum_units (revoked);
CREATE INDEX IF NOT EXISTS idx_published_audit_unit ON published_curriculum_audit (unit_id);
