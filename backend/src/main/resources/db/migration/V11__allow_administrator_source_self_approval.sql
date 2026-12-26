-- Administrator authority is intentionally sufficient for source submission and approval.
-- Source approval remains an explicit, audited action; this constraint incorrectly
-- required a second administrator and conflicted with the configured admin authority model.
ALTER TABLE approved_curriculum_sources
    DROP CONSTRAINT IF EXISTS chk_curriculum_source_second_reviewer;
