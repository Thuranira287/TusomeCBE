-- Performance & Query Optimization Indexes for Tusome CBE

CREATE INDEX IF NOT EXISTS idx_guardian_links_guardian_status
    ON guardian_links (guardian_user_id, status);

CREATE INDEX IF NOT EXISTS idx_guardian_links_learner_status
    ON guardian_links (learner_profile_id, status);

CREATE INDEX IF NOT EXISTS idx_payment_transactions_account_status
    ON payment_transactions (account_user_id, status);

CREATE INDEX IF NOT EXISTS idx_exams_learner_grade_term
    ON exams (learner_profile_id, grade, term);

CREATE INDEX IF NOT EXISTS idx_discussion_messages_thread_posted
    ON discussion_messages (thread_id, posted_at);

CREATE INDEX IF NOT EXISTS idx_audit_logs_actor_created
    ON audit_logs (actor_user_id, created_at DESC);
