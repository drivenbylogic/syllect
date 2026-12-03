import type {
  AiEvaluationRecord,
  AiPlanRecord,
  AiUsageSummary,
  CapabilityDescriptor,
  ClaimRecord,
  DocumentDetail,
  DocumentStatus,
  DocumentSummary,
  EntityDetail,
  EntitySummary,
  EvidenceRecord,
  ExecuteRunResponse,
  HealthResponse,
  MergeCandidate,
  OutcomeModuleDescriptor,
  OutcomeProfile,
  OutcomeResultRecord,
  PageResponse,
  Project,
  ProjectStatus,
  ProvenanceType,
  QualificationResultDetail,
  QualificationResultSummary,
  QualificationStatus,
  ResearchRun,
  ReviewStatus,
  SourceRecord,
  SourceStatus,
  User,
  WorkflowLog,
  WorkflowNodeInput,
  WorkflowRunDetail,
  WorkflowRunSummary,
} from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors?: Record<string, string>;

  constructor(status: number, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

function getCookie(name: string): string | null {
  const prefix = `${name}=`;
  const parts = document.cookie.split(';');
  for (const part of parts) {
    const trimmed = part.trim();
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length));
    }
  }
  return null;
}

async function ensureCsrfToken(): Promise<string | null> {
  const existing = getCookie('XSRF-TOKEN');
  if (existing) {
    return existing;
  }
  await fetch('/api/auth/csrf', { credentials: 'include' });
  return getCookie('XSRF-TOKEN');
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
    const csrfToken = await ensureCsrfToken();
    if (csrfToken) {
      headers.set('X-XSRF-TOKEN', csrfToken);
    }
  }

  const response = await fetch(path, {
    ...options,
    method,
    headers,
    credentials: 'include',
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  const isJson = contentType.includes('application/json');
  const payload = isJson ? await response.json() : null;

  if (!response.ok) {
    const message =
      (payload && typeof payload.message === 'string' && payload.message) ||
      `Request failed (${response.status})`;
    const fieldErrors =
      payload && typeof payload.fieldErrors === 'object' && payload.fieldErrors !== null
        ? (payload.fieldErrors as Record<string, string>)
        : undefined;
    throw new ApiError(response.status, message, fieldErrors);
  }

  return payload as T;
}

export const api = {
  health: () => request<HealthResponse>('/api/health'),

  auth: {
    me: () => request<User>('/api/auth/me'),
    login: (email: string, password: string) =>
      request<User>('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email, password }),
      }),
    register: (email: string, displayName: string, password: string) =>
      request<User>('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify({ email, displayName, password }),
      }),
    logout: () =>
      request<void>('/api/auth/logout', {
        method: 'POST',
      }),
  },

  projects: {
    list: (params: { status?: ProjectStatus; page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.status) search.set('status', params.status);
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<Project>>(`/api/projects${qs ? `?${qs}` : ''}`);
    },
    get: (projectId: string) => request<Project>(`/api/projects/${projectId}`),
    create: (data: { name: string; description?: string; objective: string }) =>
      request<Project>('/api/projects', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    update: (
      projectId: string,
      data: { name: string; description?: string; objective: string; status?: ProjectStatus },
    ) =>
      request<Project>(`/api/projects/${projectId}`, {
        method: 'PUT',
        body: JSON.stringify(data),
      }),
    delete: (projectId: string) =>
      request<void>(`/api/projects/${projectId}`, {
        method: 'DELETE',
      }),
  },

  runs: {
    listOutcomeProfiles: () => request<OutcomeProfile[]>('/api/outcome-profiles'),
    listAll: (params: { page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<ResearchRun>>(`/api/runs${qs ? `?${qs}` : ''}`);
    },
    listByProject: (projectId: string, params: { page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<ResearchRun>>(`/api/projects/${projectId}/runs${qs ? `?${qs}` : ''}`);
    },
    create: (projectId: string, data: { objective?: string; outcomeProfile: string }) =>
      request<ResearchRun>(`/api/projects/${projectId}/runs`, {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    execute: (runId: string) =>
      request<ExecuteRunResponse>(`/api/runs/${runId}/execute`, {
        method: 'POST',
      }),
  },

  capabilities: {
    list: () => request<CapabilityDescriptor[]>('/api/capabilities'),
  },

  workflows: {
    list: (params: { page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<WorkflowRunSummary>>(`/api/workflows${qs ? `?${qs}` : ''}`);
    },
    get: (workflowRunId: string) => request<WorkflowRunDetail>(`/api/workflows/${workflowRunId}`),
    logs: (workflowRunId: string) => request<WorkflowLog[]>(`/api/workflows/${workflowRunId}/logs`),
    create: (data: { name: string; researchRunId?: string; nodes: WorkflowNodeInput[] }) =>
      request<WorkflowRunDetail>('/api/workflows', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    cancel: (workflowRunId: string) =>
      request<WorkflowRunDetail>(`/api/workflows/${workflowRunId}/cancel`, {
        method: 'POST',
      }),
    sources: (workflowRunId: string) => request<SourceRecord[]>(`/api/workflows/${workflowRunId}/sources`),
  },

  sources: {
    list: (params: { status?: SourceStatus; page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.status) search.set('status', params.status);
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<SourceRecord>>(`/api/sources${qs ? `?${qs}` : ''}`);
    },
    process: (sourceId: string) =>
      request<{
        status: string;
        sourceId: string;
        documentId?: string;
        entityId?: string;
        resultId?: string;
      }>(`/api/sources/${sourceId}/process`, {
        method: 'POST',
      }),
  },

  documents: {
    list: (params: { status?: DocumentStatus; page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.status) search.set('status', params.status);
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<DocumentSummary>>(`/api/documents${qs ? `?${qs}` : ''}`);
    },
    get: (documentId: string) => request<DocumentDetail>(`/api/documents/${documentId}`),
  },

  entities: {
    list: (params: { page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<EntitySummary>>(`/api/entities${qs ? `?${qs}` : ''}`);
    },
    get: (entityId: string) => request<EntityDetail>(`/api/entities/${entityId}`),
    create: (data: {
      canonicalName: string;
      primaryDomain?: string;
      locationHint?: string;
      aliases?: string[];
    }) =>
      request<EntityDetail>('/api/entities', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    candidates: () => request<MergeCandidate[]>('/api/entities/candidates'),
    merge: (sourceEntityId: string, targetEntityId: string, reason?: string) =>
      request('/api/entities/merge', {
        method: 'POST',
        body: JSON.stringify({ sourceEntityId, targetEntityId, reason }),
      }),
    rejectCandidate: (candidateId: string) =>
      request<void>(`/api/entities/candidates/${candidateId}/reject`, {
        method: 'POST',
      }),
    claims: (entityId: string) => request<ClaimRecord[]>(`/api/entities/${entityId}/claims`),
    createClaim: (
      entityId: string,
      data: {
        predicate: string;
        value: string;
        provenanceType: ProvenanceType;
        evidenceIds?: string[];
      },
    ) =>
      request<ClaimRecord>(`/api/entities/${entityId}/claims`, {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    verify: (entityId: string) =>
      request<ClaimRecord[]>(`/api/entities/${entityId}/verify`, {
        method: 'POST',
      }),
  },

  evidence: {
    list: () => request<EvidenceRecord[]>('/api/evidence'),
    create: (data: { sourceUrl?: string; locator?: string; excerpt: string }) =>
      request<EvidenceRecord>('/api/evidence', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
  },

  ai: {
    createPlan: (data: { objective: string; outcomeProfile: string; execute: boolean }) =>
      request<AiPlanRecord>('/api/ai/plan', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    listPlans: () => request<AiPlanRecord[]>('/api/ai/plans'),
    usage: () => request<AiUsageSummary>('/api/ai/usage'),
    evaluations: () => request<AiEvaluationRecord[]>('/api/ai/evaluations'),
  },

  outcomes: {
    listModules: () => request<OutcomeModuleDescriptor[]>('/api/outcome-modules'),
    startWorkflow: (moduleId: string, data: { objective: string; inputs: Record<string, unknown> }) =>
      request<WorkflowRunSummary>(`/api/outcome-modules/${moduleId}/run`, {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    listResults: (params: { page?: number; size?: number } = {}) => {
      const search = new URLSearchParams();
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<OutcomeResultRecord>>(`/api/outcome-results${qs ? `?${qs}` : ''}`);
    },
  },

  results: {
    list: (params: {
      outcomeModuleId?: string;
      qualificationStatus?: QualificationStatus;
      reviewStatus?: ReviewStatus;
      search?: string;
      sortBy?: string;
      page?: number;
      size?: number;
    } = {}) => {
      const search = new URLSearchParams();
      if (params.outcomeModuleId) search.set('outcomeModuleId', params.outcomeModuleId);
      if (params.qualificationStatus) search.set('qualificationStatus', params.qualificationStatus);
      if (params.reviewStatus) search.set('reviewStatus', params.reviewStatus);
      if (params.search) search.set('search', params.search);
      if (params.sortBy) search.set('sortBy', params.sortBy);
      if (params.page !== undefined) search.set('page', String(params.page));
      if (params.size !== undefined) search.set('size', String(params.size));
      const qs = search.toString();
      return request<PageResponse<QualificationResultSummary>>(`/api/results${qs ? `?${qs}` : ''}`);
    },
    get: (resultId: string) => request<QualificationResultDetail>(`/api/results/${resultId}`),
    qualify: (data: { entityId: string; outcomeModuleId: string; strictHardFilters?: boolean }) =>
      request<QualificationResultDetail>('/api/results/qualify', {
        method: 'POST',
        body: JSON.stringify(data),
      }),
    review: (resultId: string, data: { reviewStatus: ReviewStatus; notes?: string }) =>
      request<QualificationResultDetail>(`/api/results/${resultId}/review`, {
        method: 'POST',
        body: JSON.stringify(data),
      }),
  },
};
