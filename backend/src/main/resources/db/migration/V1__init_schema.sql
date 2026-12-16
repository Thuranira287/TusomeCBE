CREATE TABLE learner_profiles (
    learner_profile_id UUID PRIMARY KEY,
    display_handle VARCHAR(100) NOT NULL,
    grade VARCHAR(10) NOT NULL,
    language VARCHAR(10) NOT NULL DEFAULT 'en',
    pathway VARCHAR(30)
);

CREATE TABLE users (
    user_id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    learner_profile_id UUID REFERENCES learner_profiles(learner_profile_id) ON DELETE SET NULL,
    created_at BIGINT NOT NULL,
    subscription_expires_at BIGINT
);
CREATE UNIQUE INDEX idx_users_email ON users (LOWER(email));
CREATE INDEX idx_users_learner_profile_id ON users (learner_profile_id);

CREATE TABLE sessions (
    token VARCHAR(100) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    created_at_millis BIGINT NOT NULL
);
CREATE INDEX idx_sessions_user_id ON sessions (user_id);

CREATE TABLE guardian_links (
    guardian_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    learner_profile_id UUID NOT NULL REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    updated_at BIGINT NOT NULL,
    PRIMARY KEY (guardian_user_id, learner_profile_id)
);

CREATE TABLE discussion_threads (
    thread_id UUID PRIMARY KEY,
    grade VARCHAR(10) NOT NULL,
    subject VARCHAR(100) NOT NULL,
    title VARCHAR(300) NOT NULL,
    author_handle VARCHAR(100) NOT NULL,
    message_count INTEGER NOT NULL DEFAULT 0,
    created_at BIGINT NOT NULL
);
CREATE INDEX idx_threads_grade ON discussion_threads (grade);

CREATE TABLE discussion_messages (
    message_id UUID PRIMARY KEY,
    thread_id UUID NOT NULL REFERENCES discussion_threads(thread_id) ON DELETE CASCADE,
    author_handle VARCHAR(100) NOT NULL,
    body_text TEXT NOT NULL,
    posted_at BIGINT NOT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'pending',
    author_learner_profile_id UUID REFERENCES learner_profiles(learner_profile_id) ON DELETE SET NULL
);
CREATE INDEX idx_messages_thread_id ON discussion_messages (thread_id);
CREATE INDEX idx_messages_moderation_status ON discussion_messages (moderation_status);

CREATE TABLE exams (
    exam_id UUID PRIMARY KEY,
    learner_profile_id UUID NOT NULL REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    grade VARCHAR(10) NOT NULL,
    term VARCHAR(50) NOT NULL,
    exam_json TEXT NOT NULL,
    answers_json TEXT NOT NULL DEFAULT '{}',
    created_at BIGINT NOT NULL
);
CREATE INDEX idx_exams_learner ON exams (learner_profile_id);
CREATE INDEX idx_exams_grade_term ON exams (grade, term);

CREATE TABLE exam_results (
    exam_id UUID PRIMARY KEY REFERENCES exams(exam_id) ON DELETE CASCADE,
    overall_band VARCHAR(20) NOT NULL,
    overall_score_percent REAL NOT NULL,
    result_json TEXT NOT NULL
);
CREATE INDEX idx_exam_results_score ON exam_results (overall_score_percent DESC);

CREATE TABLE payment_transactions (
    transaction_id UUID PRIMARY KEY,
    account_user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    provider VARCHAR(20) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    amount_kes INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    provider_reference VARCHAR(100),
    provider_receipt_number VARCHAR(100),
    created_at BIGINT NOT NULL,
    resolved_at BIGINT
);
CREATE INDEX idx_tx_account ON payment_transactions (account_user_id);
CREATE UNIQUE INDEX idx_tx_provider_reference ON payment_transactions (provider_reference) WHERE provider_reference IS NOT NULL;

CREATE TABLE gamification (
    learner_profile_id UUID PRIMARY KEY REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    total_points INTEGER NOT NULL DEFAULT 0,
    current_streak_days INTEGER NOT NULL DEFAULT 0,
    longest_streak_days INTEGER NOT NULL DEFAULT 0,
    last_activity_date VARCHAR(10),
    earned_badge_ids TEXT NOT NULL DEFAULT '[]'
);
