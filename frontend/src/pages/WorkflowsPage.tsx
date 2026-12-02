import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { GitBranch, Plus, X } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { WorkflowNodeInput, WorkflowRunStatus, WorkflowRunSummary } from '../api/types';

const SAMPLE_DAG: WorkflowNodeInput[] = [
  {
    nodeKey: 'branch_a',
    capabilityId: 'core.delay',
    params: { delayMs: 400, label: 'Branch A' },
    dependsOn: [],
  },
  {
    nodeKey: 'branch_b',
    capabilityId: 'core.echo',
    params: { message: 'Branch B completed' },
    dependsOn: [],
  },
  {
    nodeKey: 'merge_step',
    capabilityId: 'core.merge',
    params: { summary: 'Merged both parallel branches' },
    dependsOn: ['branch_a', 'branch_b'],
  },
];

export function WorkflowStatusBadge({ status }: { status: WorkflowRunStatus }) {
  const styles: Record<WorkflowRunStatus, string> = {
    PENDING: 'bg-slate-100 text-slate-700',
    RUNNING: 'bg-blue-50 text-blue-700',
    COMPLETED: 'bg-emerald-50 text-emerald-700',
    PARTIAL_SUCCESS: 'bg-amber-50 text-amber-800',
    FAILED: 'bg-red-50 text-red-700',
    CANCELLED: 'bg-slate-100 text-slate-500',
  };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}>
      {status}
    </span>
  );
}

export function WorkflowsPage() {
  const [workflows, setWorkflows] = useState<WorkflowRunSummary[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('Parallel Fan-Out & Merge');
  const [nodesJson, setNodesJson] = useState(JSON.stringify(SAMPLE_DAG, null, 2));
  const [submitting, setSubmitting] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const loadWorkflows = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.workflows.list({ page, size: 15 });
      setWorkflows(res.items);
      setTotalPages(res.totalPages);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load workflow runs');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void loadWorkflows();
  }, [loadWorkflows]);

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setCreateError(null);
    try {
      const parsedNodes = JSON.parse(nodesJson) as WorkflowNodeInput[];
      await api.workflows.create({ name, nodes: parsedNodes });
      setShowCreate(false);
      await loadWorkflows();
    } catch (err: unknown) {
      if (err instanceof SyntaxError) {
        setCreateError('Invalid JSON in DAG nodes definition');
      } else if (err instanceof ApiError) {
        setCreateError(err.message);
      } else {
        setCreateError('Failed to start workflow');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Workflows</h1>
          <p className="mt-1 text-sm text-slate-600">
            Execute and monitor persisted capability DAGs with durable queuing and recovery.
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            setCreateError(null);
            setShowCreate(true);
          }}
          className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
        >
          <Plus className="h-4 w-4" />
          New Workflow Run
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading workflows...
        </div>
      ) : workflows.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <GitBranch className="mx-auto h-8 w-8 text-slate-400" />
          <p className="mt-2 text-sm font-medium text-slate-900">No workflow runs yet</p>
          <p className="mt-1 text-sm text-slate-500">
            Launch a DAG workflow to see dependency scheduling and task execution in action.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {workflows.map((wf) => (
            <Link
              key={wf.id}
              to={`/workflows/${wf.id}`}
              className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-slate-300 sm:flex-row sm:items-center"
            >
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="text-base font-semibold text-slate-900">{wf.name}</span>
                  <WorkflowStatusBadge status={wf.status} />
                </div>
                <p className="text-xs text-slate-500">
                  Progress: {wf.tasksCompleted}/{wf.tasksTotal} completed
                  {wf.tasksFailed > 0 ? ` · ${wf.tasksFailed} failed` : ''}
                  {wf.tasksCancelled > 0 ? ` · ${wf.tasksCancelled} cancelled` : ''} · Created{' '}
                  {new Date(wf.createdAt).toLocaleString()}
                </p>
              </div>
              <span className="text-xs font-medium text-slate-600">Inspect DAG →</span>
            </Link>
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between border-t border-slate-200 pt-4 text-sm">
          <button
            type="button"
            disabled={page === 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-slate-700 disabled:opacity-40"
          >
            Previous
          </button>
          <span className="text-xs text-slate-500">
            Page {page + 1} of {totalPages}
          </span>
          <button
            type="button"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-slate-700 disabled:opacity-40"
          >
            Next
          </button>
        </div>
      )}

      {showCreate && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="w-full max-w-2xl rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-slate-900">Launch Workflow DAG</h2>
              <button
                type="button"
                onClick={() => setShowCreate(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleCreate} className="mt-4 space-y-4">
              {createError && (
                <div className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
                  {createError}
                </div>
              )}
              <div>
                <label htmlFor="wf-name" className="block text-sm font-medium text-slate-700">
                  Workflow Name
                </label>
                <input
                  id="wf-name"
                  type="text"
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label htmlFor="wf-nodes" className="block text-sm font-medium text-slate-700">
                  DAG Nodes (JSON)
                </label>
                <textarea
                  id="wf-nodes"
                  rows={12}
                  value={nodesJson}
                  onChange={(e) => setNodesJson(e.target.value)}
                  className="mt-1 block w-full rounded-lg border border-slate-300 bg-slate-50 p-3 font-mono text-xs text-slate-800"
                />
              </div>
              <div className="flex justify-end gap-3">
                <button
                  type="button"
                  onClick={() => setShowCreate(false)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                >
                  {submitting ? 'Starting...' : 'Validate & Run'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
