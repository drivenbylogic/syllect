ALTER TABLE research_runs ADD COLUMN outcome_inputs_json TEXT;

CREATE TABLE outcome_results (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE CASCADE,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    entity_id UUID REFERENCES entities(id) ON DELETE SET NULL,
    outcome_module_id VARCHAR(64) NOT NULL,
    outcome_module_version VARCHAR(32) NOT NULL,
    schema_version VARCHAR(32) NOT NULL,
    qualification_label VARCHAR(32) NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    observations_json TEXT NOT NULL,
    inferences_json TEXT NOT NULL,
    recommendations_json TEXT NOT NULL,
    evidence_ids_json TEXT NOT NULL,
    output_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_outcome_results_owner_created ON outcome_results(owner_id, created_at DESC);
CREATE INDEX idx_outcome_results_entity ON outcome_results(entity_id);
