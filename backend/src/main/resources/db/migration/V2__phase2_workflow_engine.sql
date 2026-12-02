CREATE TABLE workflow_definitions (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    version INTEGER NOT NULL,
    definition_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_workflow_definitions_owner_created ON workflow_definitions(owner_id, created_at DESC);

CREATE TABLE workflow_runs (
    id UUID PRIMARY KEY,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE SET NULL,
    workflow_definition_id UUID NOT NULL REFERENCES workflow_definitions(id) ON DELETE CASCADE,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    status VARCHAR(32) NOT NULL,
    budget_max_tasks INTEGER NOT NULL,
    budget_max_duration_seconds INTEGER NOT NULL,
    tasks_total INTEGER NOT NULL,
    tasks_completed INTEGER NOT NULL DEFAULT 0,
    tasks_failed INTEGER NOT NULL DEFAULT 0,
    tasks_cancelled INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_workflow_runs_owner_created ON workflow_runs(owner_id, created_at DESC);
CREATE INDEX idx_workflow_runs_status ON workflow_runs(status);

CREATE TABLE task_runs (
    id UUID PRIMARY KEY,
    workflow_run_id UUID NOT NULL REFERENCES workflow_runs(id) ON DELETE CASCADE,
    node_key VARCHAR(100) NOT NULL,
    capability_id VARCHAR(120) NOT NULL,
    capability_version VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    depends_on_json TEXT NOT NULL,
    condition_type VARCHAR(32) NOT NULL,
    params_json TEXT NOT NULL,
    output_json TEXT,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL,
    timeout_seconds INTEGER NOT NULL,
    next_run_at TIMESTAMP WITH TIME ZONE,
    lease_owner VARCHAR(120),
    lease_expires_at TIMESTAMP WITH TIME ZONE,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_task_runs_workflow_node UNIQUE (workflow_run_id, node_key)
);

CREATE INDEX idx_task_runs_claimable ON task_runs(status, next_run_at, created_at);
CREATE INDEX idx_task_runs_workflow_status ON task_runs(workflow_run_id, status);
CREATE INDEX idx_task_runs_lease ON task_runs(status, lease_expires_at);

CREATE TABLE task_attempts (
    id UUID PRIMARY KEY,
    task_run_id UUID NOT NULL REFERENCES task_runs(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL,
    worker_id VARCHAR(120) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT,
    error_message TEXT,
    retryable BOOLEAN
);

CREATE INDEX idx_task_attempts_task_attempt ON task_attempts(task_run_id, attempt_number);

CREATE TABLE workflow_execution_logs (
    id UUID PRIMARY KEY,
    workflow_run_id UUID NOT NULL REFERENCES workflow_runs(id) ON DELETE CASCADE,
    task_run_id UUID REFERENCES task_runs(id) ON DELETE CASCADE,
    level VARCHAR(16) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_workflow_logs_run_created ON workflow_execution_logs(workflow_run_id, created_at ASC);
