export type ProjectStatus = 'ACTIVE' | 'ARCHIVED';
export type ResearchRunStatus = 'PLANNED' | 'RUNNING' | 'COMPLETED' | 'FAILED';

export interface User {
  id: string;
  email: string;
  displayName: string;
  createdAt: string;
}

export interface Project {
  id: string;
  name: string;
  description: string | null;
  objective: string;
  status: ProjectStatus;
  createdAt: string;
  updatedAt: string;
}

export interface ResearchRun {
  id: string;
  projectId: string;
  objective: string;
  outcomeProfile: string;
  status: ResearchRunStatus;
  createdAt: string;
  updatedAt: string;
}

export interface ExecuteRunResponse {
  run: ResearchRun;
  workflowRunId: string;
}

export interface OutcomeProfile {
  id: string;
  displayName: string;
  description: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface HealthResponse {
  status: string;
  service: string;
  timestamp: string;
}

export type WorkflowRunStatus =
  | 'PENDING'
  | 'RUNNING'
  | 'COMPLETED'
  | 'PARTIAL_SUCCESS'
  | 'FAILED'
  | 'CANCELLED';

export type TaskStatus =
  | 'PENDING'
  | 'READY'
  | 'RUNNING'
  | 'RETRYING'
  | 'COMPLETED'
  | 'FAILED'
  | 'CANCELLED'
  | 'WAITING_FOR_APPROVAL';

export interface CapabilityField {
  name: string;
  type: 'STRING' | 'INTEGER' | 'BOOLEAN' | 'OBJECT' | 'ARRAY';
  required: boolean;
  description: string;
}

export interface CapabilityDescriptor {
  id: string;
  version: string;
  description: string;
  inputSchema: CapabilityField[];
  outputSchema: CapabilityField[];
  defaultTimeoutSeconds: number;
  defaultMaxRetries: number;
}

export interface WorkflowNodeInput {
  nodeKey: string;
  capabilityId: string;
  params: Record<string, unknown>;
  dependsOn: string[];
  conditionType?: 'ON_ALL_SUCCESS' | 'ON_ANY_SUCCESS' | 'ALWAYS';
  timeoutSeconds?: number;
  maxRetries?: number;
}

export interface WorkflowRunSummary {
  id: string;
  researchRunId: string | null;
  name: string;
  status: WorkflowRunStatus;
  tasksTotal: number;
  tasksCompleted: number;
  tasksFailed: number;
  tasksCancelled: number;
  budgetMaxTasks: number;
  budgetMaxDurationSeconds: number;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  updatedAt: string;
}

export interface TaskRun {
  id: string;
  nodeKey: string;
  capabilityId: string;
  capabilityVersion: string;
  status: TaskStatus;
  dependsOn: string[];
  conditionType: string;
  attemptCount: number;
  maxRetries: number;
  timeoutSeconds: number;
  output: Record<string, unknown> | null;
  lastError: string | null;
  startedAt: string | null;
  completedAt: string | null;
}

export interface WorkflowRunDetail extends WorkflowRunSummary {
  tasks: TaskRun[];
}

export interface WorkflowLog {
  id: string;
  taskRunId: string | null;
  level: string;
  message: string;
  createdAt: string;
}

export type SourceStatus = 'DISCOVERED' | 'ACQUIRED' | 'BLOCKED' | 'FAILED' | 'SKIPPED';
export type SourceType = 'SEARCH_RESULT' | 'WEB_PAGE';
export type AcquisitionMethod = 'NONE' | 'HTTP' | 'BROWSER';

export interface SourceRecord {
  id: string;
  workflowRunId: string | null;
  researchRunId: string | null;
  url: string;
  canonicalUrl: string | null;
  domain: string;
  sourceType: SourceType;
  acquisitionMethod: AcquisitionMethod;
  status: SourceStatus;
  httpStatus: number | null;
  contentType: string | null;
  contentHash: string | null;
  title: string | null;
  textExcerpt: string | null;
  failureReason: string | null;
  discoveredAt: string;
  retrievedAt: string | null;
  createdAt: string;
}

export type DocumentStatus = 'PROCESSED' | 'FAILED' | 'UNSUPPORTED';

export interface DocumentSummary {
  id: string;
  sourceId: string;
  workflowRunId: string | null;
  detectedMimeType: string;
  processingVersion: string;
  status: DocumentStatus;
  title: string | null;
  language: string | null;
  pageCount: number | null;
  sectionCount: number;
  normalizedCharCount: number;
  contentHash: string | null;
  failureReason: string | null;
  processedAt: string | null;
  createdAt: string;
}

export interface DocumentSection {
  id: string;
  sectionIndex: number;
  heading: string | null;
  locator: string;
  normalizedText: string;
  charCount: number;
}

export interface DocumentDetail extends DocumentSummary {
  artifactKey: string | null;
  normalizedTextPreview: string | null;
  metadata: Record<string, unknown>;
  links: string[];
  extractedData: Record<string, unknown>;
  sections: DocumentSection[];
}

export type EntityStatus = 'ACTIVE' | 'MERGED';
export type ProvenanceType = 'SOURCE_BACKED' | 'USER_PROVIDED' | 'INFERRED';
export type VerificationStatus = 'UNVERIFIED' | 'VERIFIED' | 'CONTRADICTED' | 'STALE';
export type EvidenceStance = 'SUPPORTING' | 'CONTRADICTING';

export interface EntitySummary {
  id: string;
  entityType: 'ORGANIZATION';
  canonicalName: string;
  normalizedName: string;
  primaryDomain: string | null;
  locationHint: string | null;
  status: EntityStatus;
  mergedIntoEntityId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface EntityDetail extends EntitySummary {
  aliases: { id: string; aliasName: string; normalizedAlias: string }[];
  identifiers: { id: string; idType: string; idValue: string }[];
  relationships: {
    id: string;
    fromEntityId: string;
    toEntityId: string;
    relationshipType: string;
    confidence: number;
  }[];
}

export interface MergeCandidate {
  id: string;
  sourceEntityId: string;
  targetEntityId: string;
  matchScore: number;
  matchReasons: string[];
  status: string;
  createdAt: string;
}

export interface EvidenceRecord {
  id: string;
  sourceId: string | null;
  documentId: string | null;
  sourceUrl: string | null;
  contentHash: string | null;
  locator: string | null;
  excerpt: string;
  extractionMethod: string;
  retrievedAt: string;
}

export interface ClaimRecord {
  id: string;
  entityId: string;
  predicate: string;
  value: string;
  provenanceType: ProvenanceType;
  verificationStatus: VerificationStatus;
  confidence: number;
  observedAt: string;
  freshUntil: string | null;
  evidence: { stance: EvidenceStance; evidence: EvidenceRecord }[];
}

export interface AiPlanRecord {
  id: string;
  researchRunId: string | null;
  workflowRunId: string | null;
  objective: string;
  outcomeProfile: string;
  interpretedJson: string;
  planDagJson: string;
  rationale: string | null;
  promptVersion: string;
  modelName: string;
  status: string;
  createdAt: string;
}

export interface AiUsageRecord {
  id: string;
  taskKey: string;
  promptId: string;
  promptVersion: string;
  modelProfile: string;
  providerId: string;
  modelName: string;
  inputTokens: number;
  outputTokens: number;
  latencyMs: number;
  estimatedCostUsd: number;
  status: string;
  errorMessage: string | null;
  createdAt: string;
}

export interface AiUsageSummary {
  totalCalls: number;
  totalInputTokens: number;
  totalOutputTokens: number;
  totalEstimatedCostUsd: number;
  recentCalls: AiUsageRecord[];
}

export interface AiEvaluationRecord {
  id: string;
  workflowRunId: string | null;
  evaluationType: string;
  score: number;
  passed: boolean;
  detailsJson: string;
  createdAt: string;
}

export interface OutcomeModuleDescriptor {
  id: string;
  version: string;
  displayName: string;
  description: string;
  inputSchema: { name: string; type: string; required: boolean; description: string }[];
  extractionSchemaFields: string[];
  outputSchemaVersion: string;
  scoringRules: { name: string; weight: number; description: string }[];
  defaultMaxTasks: number;
  defaultMaxDurationSeconds: number;
  promptFocus: string;
}

export interface OutcomeResultRecord {
  id: string;
  researchRunId: string | null;
  workflowRunId: string | null;
  entityId: string | null;
  outcomeModuleId: string;
  outcomeModuleVersion: string;
  schemaVersion: string;
  qualificationLabel: string;
  score: number;
  observations: unknown[];
  inferences: string[];
  recommendations: string[];
  evidenceIds: string[];
  structuredOutput: Record<string, unknown>;
  createdAt: string;
}

export type QualificationStatus = 'QUALIFIED' | 'EXCLUDED' | 'NEEDS_REVIEW' | 'INSUFFICIENT_DATA';
export type ReviewStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CONTACTED';

export interface ScoreFactor {
  criterion: string;
  weight: number;
  earnedScore: number;
  maxScore: number;
  missingData: boolean;
  evidenceIds: string[];
  rationale: string;
}

export interface QualificationResultSummary {
  id: string;
  entityId: string;
  entityName: string;
  primaryDomain: string | null;
  outcomeModuleId: string;
  scoreVersion: string;
  totalScore: number;
  qualificationStatus: QualificationStatus;
  reviewStatus: ReviewStatus;
  reviewNotes: string | null;
  reviewedAt: string | null;
  updatedAt: string;
}

export interface QualificationResultDetail extends QualificationResultSummary {
  researchRunId: string | null;
  workflowRunId: string | null;
  exclusionReasons: string[];
  scoreBreakdown: ScoreFactor[];
  observations: {
    claimId: string;
    predicate: string;
    value: string;
    verificationStatus: string;
    confidence: number;
    evidenceIds: string[];
  }[];
  inferences: string[];
  recommendations: string[];
  uncertaintyNotes: string[];
  evidenceIds: string[];
  auditTrail: {
    id: string;
    previousReviewStatus: ReviewStatus;
    newReviewStatus: ReviewStatus;
    notes: string | null;
    createdAt: string;
  }[];
  createdAt: string;
}
