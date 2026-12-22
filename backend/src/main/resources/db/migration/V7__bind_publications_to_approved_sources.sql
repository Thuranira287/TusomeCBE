ALTER TABLE published_curriculum_units
    ADD COLUMN source_id UUID REFERENCES approved_curriculum_sources(source_id) ON DELETE RESTRICT;

CREATE INDEX idx_published_units_source ON published_curriculum_units (source_id);
