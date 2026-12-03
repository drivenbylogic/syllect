import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Play, RefreshCw } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { ResearchRun } from '../api/types';
import { RunStatusBadge } from '../components/StatusBadge';

export function RunsPage() {
  const [runs, setRuns] = useState<ResearchRun[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [executingId, setExecutingId] = useState<string | null>(null);
  const [launchedWorkflow, setLaunchedWorkflow] = useState<{ runId: string; workflowId: string } | null>(null);

  const loadRuns = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.runs.listAll({ page, size: 15 });
      setRuns(res.items);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load research runs');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void loadRuns();
  }, [loadRuns]);

  async function handleExecute(runId: string) {
    setExecutingId(runId);
    setError(null);
    try {
      const res = await api.runs.execute(runId);
      setLaunchedWorkflow({ runId, workflowId: res.workflowRunId });
      await loadRuns();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to execute research run');
    } finally {
      setExecutingId(null);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Research Runs</h1>
          <p className="mt-1 text-sm text-slate-600">
            Execute and monitor research sessions across your projects.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <span className="text-xs text-slate-500">{totalElements} total</span>
          <button
            type="button"
            onClick={() => void loadRuns()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </button>
        </div>
      </div>

      {launchedWorkflow && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-900">
          <span>
            Research pipeline started. Discovery, fetch, document processing, entity resolution,
            and qualification are running in the background.
          </span>
          <Link
            to={`/workflows/${launchedWorkflow.workflowId}`}
            className="font-semibold underline hover:text-emerald-700"
          >
            View Workflow Progress →
          </Link>
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading research runs...
        </div>
      ) : runs.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <p className="text-sm font-medium text-slate-900">No research runs yet</p>
          <p className="mt-1 text-sm text-slate-500">
            Open any project to launch your first research run.
          </p>
          <Link
            to="/projects"
            className="mt-4 inline-block rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            Go to Projects
          </Link>
        </div>
      ) : (
        <div className="space-y-3">
          {runs.map((run) => (
            <div
              key={run.id}
              className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center"
            >
              <div className="min-w-0 space-y-1">
                <p className="text-sm font-medium text-slate-900">{run.objective}</p>
                <p className="text-xs text-slate-500">
                  Outcome profile: <span className="font-medium">{run.outcomeProfile}</span> ·
                  Created {new Date(run.createdAt).toLocaleString()}
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-2.5">
                <RunStatusBadge status={run.status} />
                {(run.status === 'PLANNED' || run.status === 'FAILED') && (
                  <button
                    type="button"
                    disabled={executingId === run.id}
                    onClick={() => void handleExecute(run.id)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                  >
                    <Play className="h-3.5 w-3.5" />
                    {executingId === run.id ? 'Starting...' : 'Run Now'}
                  </button>
                )}
                {run.status === 'COMPLETED' && (
                  <Link
                    to="/results"
                    className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-medium text-emerald-700 hover:bg-emerald-100"
                  >
                    View Results
                  </Link>
                )}
                <Link
                  to={`/projects/${run.projectId}`}
                  className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  View Project
                </Link>
              </div>
            </div>
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between border-t border-slate-200 pt-4 text-sm">
          <button
            type="button"
            disabled={page === 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-slate-700 hover:bg-slate-50 disabled:opacity-40"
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
            className="rounded-lg border border-slate-300 px-3 py-1.5 text-slate-700 hover:bg-slate-50 disabled:opacity-40"
          >
            Next
          </button>
        </div>
      )}
    </div>
  );
}
