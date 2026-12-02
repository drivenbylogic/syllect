CREATE TABLE entities (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entity_type VARCHAR(32) NOT NULL,
    canonical_name VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    primary_domain VARCHAR(255),
    location_hint VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    merged_into_entity_id UUID REFERENCES entities(id) ON DELETE SET NULL,
    metadata_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_entities_owner_status ON entities(owner_id, status, updated_at DESC);
CREATE INDEX idx_entities_owner_norm_name ON entities(owner_id, normalized_name);
CREATE INDEX idx_entities_owner_domain ON entities(owner_id, primary_domain);

CREATE TABLE entity_aliases (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    alias_name VARCHAR(255) NOT NULL,
    normalized_alias VARCHAR(255) NOT NULL,
    source_id UUID REFERENCES sources(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_entity_aliases_entity ON entity_aliases(entity_id);
CREATE INDEX idx_entity_aliases_norm ON entity_aliases(normalized_alias);

CREATE TABLE entity_identifiers (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    id_type VARCHAR(64) NOT NULL,
    id_value VARCHAR(255) NOT NULL,
    normalized_value VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_entity_identifier UNIQUE (entity_id, id_type, normalized_value)
);

CREATE INDEX idx_entity_identifiers_lookup ON entity_identifiers(id_type, normalized_value);

CREATE TABLE entity_relationships (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    from_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    to_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    relationship_type VARCHAR(64) NOT NULL,
    source_id UUID REFERENCES sources(id) ON DELETE SET NULL,
    confidence DOUBLE PRECISION NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_entity_relationships_from ON entity_relationships(from_entity_id);
CREATE INDEX idx_entity_relationships_to ON entity_relationships(to_entity_id);

CREATE TABLE entity_merge_candidates (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    target_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    match_score DOUBLE PRECISION NOT NULL,
    match_reasons_json TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_merge_candidates_owner_status ON entity_merge_candidates(owner_id, status);

CREATE TABLE entity_merge_history (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    target_entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    reason TEXT,
    snapshot_json TEXT NOT NULL,
    reverted BOOLEAN NOT NULL DEFAULT FALSE,
    merged_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reverted_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE evidence (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_id UUID REFERENCES sources(id) ON DELETE SET NULL,
    document_id UUID REFERENCES documents(id) ON DELETE SET NULL,
    source_url TEXT,
    content_hash VARCHAR(128),
    locator VARCHAR(255),
    excerpt TEXT NOT NULL,
    extraction_method VARCHAR(64) NOT NULL,
    retrieved_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_evidence_owner_source ON evidence(owner_id, source_id);

CREATE TABLE claims (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entity_id UUID NOT NULL REFERENCES entities(id) ON DELETE CASCADE,
    predicate VARCHAR(120) NOT NULL,
    claim_value TEXT NOT NULL,
    normalized_value VARCHAR(512) NOT NULL,
    provenance_type VARCHAR(32) NOT NULL,
    verification_status VARCHAR(32) NOT NULL,
    confidence DOUBLE PRECISION NOT NULL,
    observed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    fresh_until TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_claims_entity_predicate ON claims(entity_id, predicate);

CREATE TABLE claim_evidence (
    id UUID PRIMARY KEY,
    claim_id UUID NOT NULL REFERENCES claims(id) ON DELETE CASCADE,
    evidence_id UUID NOT NULL REFERENCES evidence(id) ON DELETE CASCADE,
    stance VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_claim_evidence UNIQUE (claim_id, evidence_id)
);
