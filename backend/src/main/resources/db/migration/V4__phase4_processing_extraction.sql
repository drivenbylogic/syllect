CREATE TABLE documents (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_id UUID NOT NULL REFERENCES sources(id) ON DELETE CASCADE,
    workflow_run_id UUID REFERENCES workflow_runs(id) ON DELETE SET NULL,
    detected_mime_type VARCHAR(255) NOT NULL,
    processing_version VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    title TEXT,
    language VARCHAR(32),
    page_count INTEGER,
    section_count INTEGER NOT NULL DEFAULT 0,
    normalized_char_count INTEGER NOT NULL DEFAULT 0,
    content_hash VARCHAR(128),
    artifact_key VARCHAR(512),
    normalized_text_preview TEXT,
    metadata_json TEXT,
    links_json TEXT,
    extracted_data_json TEXT,
    failure_reason TEXT,
    processed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_documents_owner_created ON documents(owner_id, created_at DESC);
CREATE INDEX idx_documents_source ON documents(source_id, created_at DESC);

CREATE TABLE document_sections (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    section_index INTEGER NOT NULL,
    heading TEXT,
    locator VARCHAR(255) NOT NULL,
    normalized_text TEXT NOT NULL,
    char_count INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_document_sections_doc_idx ON document_sections(document_id, section_index ASC);
