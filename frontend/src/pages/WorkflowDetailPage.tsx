import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, RefreshCw, StopCircle } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { SourceRecord, TaskStatus, WorkflowLog, WorkflowRunDetail } from '../api/types';
import { SourceStatusBadge } from './SourcesPage';
import { WorkflowStatusBadge } from './WorkflowsPage';

function TaskStatusBadge({ status }: { status: TaskStatus }) {
  const styles: Record<TaskStatus, string> = {
    PENDING: 'bg-slate-100 text-slate-600',
    READY: 'bg-sky-50 text-sky-700',
    RUNNING: 'bg-blue-50 text-blue-700',
    RETRYING: 'bg-amber-50 text-amber-800',
    COMPLETED: 'bg-emerald-50 text-emerald-700',
    FAILED: 'bg-red-50 text-red-700',
    CANCELLED: 'bg-slate-100 text-slate-500',
    WAITING_FOR_APPROVAL: 'bg-purple-50 text-purple-700',
  };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}>
      {status}
    </span>
  );
}

export function WorkflowDetailPage() {
  const { workflowRunId } = useParams<{ workflowRunId: string }>();
  const [workflow, setWorkflow] = useState<WorkflowRunDetail | null>(null);
  const [logs, setLogs] = useState<WorkflowLog[]>([]);
  const [sources, setSources] = useState<SourceRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [cancelling, setCancelling] = useState(false);

  const loadData = useCallback(async () => {
    if (!workflowRunId) return;
    try {
      const [wfRes, logsRes, sourcesRes] = await Promise.all([
        api.workflows.get(workflowRunId),
        api.workflows.logs(workflowRunId),
        api.workflows.sources(workflowRunId),
      ]);
      setWorkflow(wfRes);
      setLogs(logsRes);
      setSources(sourcesRes);
      setError(null);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load workflow');
    } finally {
      setLoading(false);
    }
  }, [workflowRunId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  // Auto-poll while workflow is active
  useEffect(() => {
    if (!workflow || (workflow.status !== 'PENDING' && workflow.status !== 'RUNNING')) {
      return;
    }
    const timer = window.setInterval(() => {
      void loadData();
    }, 800);
    return () => window.clearInterval(timer);
  }, [workflow, loadData]);

  async function handleCancel() {
    if (!workflowRunId) return;
    setCancelling(true);
    try {
      const updated = await api.workflows.cancel(workflowRunId);
      setWorkflow(updated);
      const logsRes = await api.workflows.logs(workflowRunId);
      setLogs(logsRes);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to cancel workflow');
    } finally {
      setCancelling(false);
    }
  }

  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading workflow...
      </div>
    );
  }

  if (error || !workflow) {
    return (
      <div className="space-y-4">
        <Link to="/workflows" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600">
          <ArrowLeft className="h-4 w-4" /> Back to Workflows
        </Link>
        <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          {error ?? 'Workflow not found'}
        </div>
      </div>
    );
  }

  const isActive = workflow.status === 'PENDING' || workflow.status === 'RUNNING';

  return (
    <div className="space-y-6">
      <Link to="/workflows" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900">
        <ArrowLeft className="h-4 w-4" /> Back to Workflows
      </Link>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
                {workflow.name}
              </h1>
              <WorkflowStatusBadge status={workflow.status} />
            </div>
            <p className="text-xs text-slate-500">
              Completed {workflow.tasksCompleted}/{workflow.tasksTotal} · Failed {workflow.tasksFailed}{' '}
              · Cancelled {workflow.tasksCancelled} · Created{' '}
              {new Date(workflow.createdAt).toLocaleString()}
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void loadData()}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw className="h-4 w-4" /> Refresh
            </button>
            {isActive && (
              <button
                type="button"
                disabled={cancelling}
                onClick={() => void handleCancel()}
                className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 px-3 py-1.5 text-sm font-medium text-red-600 hover:bg-red-50 disabled:opacity-50"
              >
                <StopCircle className="h-4 w-4" /> {cancelling ? 'Cancelling...' : 'Cancel Run'}
              </button>
            )}
          </div>
        </div>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <h2 className="text-base font-semibold text-slate-900">DAG Nodes ({workflow.tasks.length})</h2>
        <div className="mt-4 space-y-3">
          {workflow.tasks.map((task) => (
            <div key={task.id} className="rounded-lg border border-slate-200 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="font-mono text-sm font-semibold text-slate-900">
                    {task.nodeKey}
                  </span>
                  <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-700">
                    {task.capabilityId}@{task.capabilityVersion}
                  </span>
                  <TaskStatusBadge status={task.status} />
                </div>
                <span className="text-xs text-slate-500">
                  Attempts: {task.attemptCount} (max retries: {task.maxRetries})
                </span>
              </div>

              {task.dependsOn.length > 0 && (
                <p className="mt-1.5 text-xs text-slate-500">
                  Depends on: <span className="font-mono">{task.dependsOn.join(', ')}</span> (
                  {task.conditionType})
                </p>
              )}

              {task.lastError && (
                <p className="mt-2 rounded bg-red-50 px-2.5 py-1.5 text-xs text-red-700">
                  {task.lastError}
                </p>
              )}

              {task.output && (
                <pre className="mt-2 overflow-x-auto rounded bg-slate-50 p-2.5 font-mono text-xs text-slate-700">
                  {JSON.stringify(task.output, null, 2)}
                </pre>
              )}
            </div>
          ))}
        </div>
      </section>

      {sources.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">
            Discovered & Acquired Sources ({sources.length})
          </h2>
          <ul className="mt-3 divide-y divide-slate-100">
            {sources.map((src) => (
              <li key={src.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium text-slate-900">
                    {src.title || src.url}
                  </p>
                  <p className="truncate text-xs text-slate-500">
                    {src.url} · {src.acquisitionMethod}
                    {src.httpStatus ? ` · HTTP ${src.httpStatus}` : ''}
                  </p>
                </div>
                <SourceStatusBadge status={src.status} />
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <h2 className="text-base font-semibold text-slate-900">Execution Logs</h2>
        {logs.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No logs recorded yet.</p>
        ) : (
          <div className="mt-3 max-h-80 space-y-1.5 overflow-y-auto rounded-lg bg-slate-900 p-4 font-mono text-xs text-slate-200">
            {logs.map((entry) => (
              <div key={entry.id}>
                <span className="text-slate-400">
                  [{new Date(entry.createdAt).toLocaleTimeString()}]
                </span>{' '}
                <span
                  className={
                    entry.level === 'ERROR'
                      ? 'text-red-400'
                      : entry.level === 'WARN'
                        ? 'text-amber-300'
                        : 'text-emerald-300'
                  }
                >
                  {entry.level}
                </span>{' '}
                <span>{entry.message}</span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
