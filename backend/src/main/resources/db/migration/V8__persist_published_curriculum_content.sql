ALTER TABLE published_curriculum_units
    ADD COLUMN content_json TEXT;

UPDATE published_curriculum_units
SET revoked = TRUE,
    revoked_at = (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT,
    revoke_reason = 'Re-publication required under verified source policy'
WHERE source_id IS NULL OR content_json IS NULL;

ALTER TABLE published_curriculum_units
    ADD CONSTRAINT chk_published_unit_payload
    CHECK (revoked OR (source_id IS NOT NULL AND content_json IS NOT NULL));
