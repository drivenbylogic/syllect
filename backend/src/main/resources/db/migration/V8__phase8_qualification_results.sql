CREATE TABLE qualification_results (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE SET NULL,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    outcome_module_id VARCHAR(64) NOT NULL,
    score_version VARCHAR(32) NOT NULL,
    total_score DOUBLE PRECISION NOT NULL,
    qualification_status VARCHAR(32) NOT NULL,
    exclusion_reasons_json TEXT NOT NULL,
    score_breakdown_json TEXT NOT NULL,
    observations_json TEXT NOT NULL,
    inferences_json TEXT NOT NULL,
    recommendations_json TEXT NOT NULL,
    uncertainty_notes_json TEXT NOT NULL,
    evidence_ids_json TEXT NOT NULL,
    review_status VARCHAR(32) NOT NULL,
    review_notes TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_qual_results_owner_score ON qualification_results(owner_id, total_score DESC);
CREATE INDEX idx_qual_results_owner_status ON qualification_results(owner_id, qualification_status, review_status);

CREATE TABLE qualification_review_audit (
    id UUID PRIMARY KEY,
    qualification_result_id UUID NOT NULL REFERENCES qualification_results(id) ON DELETE CASCADE,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    previous_review_status VARCHAR(32) NOT NULL,
    new_review_status VARCHAR(32) NOT NULL,
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_qual_audit_result ON qualification_review_audit(qualification_result_id, created_at DESC);
