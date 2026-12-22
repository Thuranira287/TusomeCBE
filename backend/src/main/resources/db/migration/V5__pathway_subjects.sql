-- Backend Senior School Pathway & Elective Subjects Selection Schema

CREATE TABLE IF NOT EXISTS learner_pathway_selections (
    learner_profile_id UUID PRIMARY KEY REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    pathway VARCHAR(50) NOT NULL,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS learner_pathway_subjects (
    learner_profile_id UUID NOT NULL REFERENCES learner_profiles(learner_profile_id) ON DELETE CASCADE,
    subject_id VARCHAR(100) NOT NULL,
    selected_at BIGINT NOT NULL,
    PRIMARY KEY (learner_profile_id, subject_id)
);

CREATE INDEX IF NOT EXISTS idx_learner_pathway_subjects_profile ON learner_pathway_subjects (learner_profile_id);
