ALTER TABLE users
    ALTER COLUMN email DROP NOT NULL;

ALTER TABLE users
    ADD COLUMN phone_number VARCHAR(20);

CREATE UNIQUE INDEX idx_users_phone_number
    ON users (phone_number)
    WHERE phone_number IS NOT NULL;

CREATE TABLE learner_phone_verifications (
    challenge_id UUID PRIMARY KEY,
    phone_number VARCHAR(20) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    grade VARCHAR(10) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    otp_hash VARCHAR(64) NOT NULL,
    otp_salt VARCHAR(32) NOT NULL,
    expires_at BIGINT NOT NULL,
    resend_available_at BIGINT NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    created_at BIGINT NOT NULL,
    consumed_at BIGINT
);

CREATE UNIQUE INDEX idx_learner_phone_verifications_active_phone
    ON learner_phone_verifications (phone_number)
    WHERE consumed_at IS NULL;
CREATE INDEX idx_learner_phone_verifications_expiry
    ON learner_phone_verifications (expires_at);
