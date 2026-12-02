CREATE TABLE sources (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    research_run_id UUID REFERENCES research_runs(id) ON DELETE SET NULL,
    url TEXT NOT NULL,
    canonical_url TEXT,
    domain VARCHAR(255) NOT NULL,
    source_type VARCHAR(32) NOT NULL,
    acquisition_method VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    http_status INTEGER,
    content_type VARCHAR(255),
    content_hash VARCHAR(128),
    title TEXT,
    text_excerpt TEXT,
    metadata_json TEXT,
    failure_reason TEXT,
    discovered_at TIMESTAMP WITH TIME ZONE NOT NULL,
    retrieved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_sources_owner_created ON sources(owner_id, created_at DESC);
CREATE INDEX idx_sources_workflow_created ON sources(workflow_run_id, created_at DESC);
CREATE INDEX idx_sources_domain_status ON sources(domain, status);
