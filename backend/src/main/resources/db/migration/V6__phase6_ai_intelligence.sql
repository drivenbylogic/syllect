CREATE TABLE ai_usage_metrics (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE SET NULL,
    task_key VARCHAR(100) NOT NULL,
    prompt_id VARCHAR(120) NOT NULL,
    prompt_version VARCHAR(32) NOT NULL,
    model_profile VARCHAR(64) NOT NULL,
    provider_id VARCHAR(64) NOT NULL,
    model_name VARCHAR(120) NOT NULL,
    input_tokens INTEGER NOT NULL DEFAULT 0,
    output_tokens INTEGER NOT NULL DEFAULT 0,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    estimated_cost_usd DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    status VARCHAR(32) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_ai_usage_owner_created ON ai_usage_metrics(owner_id, created_at DESC);

CREATE TABLE ai_plans (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE SET NULL,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    objective TEXT NOT NULL,
    outcome_profile VARCHAR(64) NOT NULL,
    interpreted_json TEXT NOT NULL,
    plan_dag_json TEXT NOT NULL,
    rationale TEXT,
    prompt_version VARCHAR(32) NOT NULL,
    model_name VARCHAR(120) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_ai_plans_owner_created ON ai_plans(owner_id, created_at DESC);

CREATE TABLE ai_evaluations (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    evaluation_type VARCHAR(64) NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    passed BOOLEAN NOT NULL,
    details_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_ai_evals_owner_created ON ai_evaluations(owner_id, created_at DESC);
