CREATE TABLE IF NOT EXISTS password_reset_tokens (
    token VARCHAR(120) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    expires_at BIGINT NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX IF NOT EXISTS idx_reset_tokens_user_id ON password_reset_tokens (user_id);

CREATE TABLE IF NOT EXISTS synced_events (
    event_id VARCHAR(120) PRIMARY KEY,
    learner_profile_id UUID NOT NULL REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    event_type VARCHAR(60) NOT NULL,
    unit_id VARCHAR(120),
    synced_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_synced_events_learner ON synced_events (learner_profile_id);

CREATE TABLE IF NOT EXISTS teacher_assignments (
    assignment_id UUID PRIMARY KEY,
    teacher_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    grade VARCHAR(10) NOT NULL,
    subject VARCHAR(100) NOT NULL,
    title VARCHAR(300) NOT NULL,
    unit_id VARCHAR(120) NOT NULL,
    due_date_text VARCHAR(80) NOT NULL,
    created_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_assignments_grade ON teacher_assignments (grade);

CREATE TABLE IF NOT EXISTS audit_logs (
    log_id UUID PRIMARY KEY,
    actor_user_id UUID,
    actor_role VARCHAR(30) NOT NULL,
    action VARCHAR(120) NOT NULL,
    target_id VARCHAR(120) NOT NULL,
    created_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs (created_at DESC);

CREATE TABLE IF NOT EXISTS tutor_feedback (
    feedback_id UUID PRIMARY KEY,
    unit_id VARCHAR(120) NOT NULL,
    rating VARCHAR(30) NOT NULL,
    report_unsafe BOOLEAN NOT NULL DEFAULT FALSE,
    comment_text TEXT NOT NULL DEFAULT '',
    created_at BIGINT NOT NULL
);
