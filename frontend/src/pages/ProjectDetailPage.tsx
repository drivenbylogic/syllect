import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Pencil, Play, PlayCircle, RefreshCw, Trash2 } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { OutcomeProfile, Project, ResearchRun } from '../api/types';
import { ProjectFormModal } from '../components/ProjectFormModal';
import { ProjectStatusBadge, RunStatusBadge } from '../components/StatusBadge';

export function ProjectDetailPage() {
  const { projectId } = useParams<{ projectId: string }>();
  const navigate = useNavigate();

  const [project, setProject] = useState<Project | null>(null);
  const [runs, setRuns] = useState<ResearchRun[]>([]);
  const [profiles, setProfiles] = useState<OutcomeProfile[]>([]);
  const [selectedProfile, setSelectedProfile] = useState('commercial-prospecting');
  const [runObjective, setRunObjective] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [runSubmitting, setRunSubmitting] = useState(false);
  const [executingRunId, setExecutingRunId] = useState<string | null>(null);
  const [launchedWorkflowId, setLaunchedWorkflowId] = useState<string | null>(null);
  const [runError, setRunError] = useState<string | null>(null);
  const [showEditModal, setShowEditModal] = useState(false);

  const loadData = useCallback(async () => {
    if (!projectId) return;
    setLoading(true);
    setError(null);
    try {
      const [projectRes, runsRes, profilesRes] = await Promise.all([
        api.projects.get(projectId),
        api.runs.listByProject(projectId, { page: 0, size: 20 }),
        api.runs.listOutcomeProfiles(),
      ]);
      setProject(projectRes);
      setRuns(runsRes.items);
      setProfiles(profilesRes);
      if (profilesRes.length > 0 && !profilesRes.some((p) => p.id === selectedProfile)) {
        setSelectedProfile(profilesRes[0].id);
      }
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load project');
    } finally {
      setLoading(false);
    }
  }, [projectId, selectedProfile]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function createRun(executeImmediately: boolean) {
    if (!projectId) return;
    setRunSubmitting(true);
    setRunError(null);
    try {
      const created = await api.runs.create(projectId, {
        objective: runObjective.trim() ? runObjective : undefined,
        outcomeProfile: selectedProfile,
      });
      if (executeImmediately) {
        const execRes = await api.runs.execute(created.id);
        setLaunchedWorkflowId(execRes.workflowRunId);
      }
      setRunObjective('');
      const runsRes = await api.runs.listByProject(projectId, { page: 0, size: 20 });
      setRuns(runsRes.items);
    } catch (err: unknown) {
      setRunError(err instanceof ApiError ? err.message : 'Failed to launch research run');
    } finally {
      setRunSubmitting(false);
    }
  }

  async function handleCreateRun(e: FormEvent) {
    e.preventDefault();
    await createRun(true);
  }

  async function handleExecuteExisting(runId: string) {
    if (!projectId) return;
    setExecutingRunId(runId);
    setRunError(null);
    try {
      const execRes = await api.runs.execute(runId);
      setLaunchedWorkflowId(execRes.workflowRunId);
      const runsRes = await api.runs.listByProject(projectId, { page: 0, size: 20 });
      setRuns(runsRes.items);
    } catch (err: unknown) {
      setRunError(err instanceof ApiError ? err.message : 'Failed to execute research run');
    } finally {
      setExecutingRunId(null);
    }
  }

  async function handleDeleteProject() {
    if (!project) return;
    if (!window.confirm(`Delete project "${project.name}"? This cannot be undone.`)) {
      return;
    }
    try {
      await api.projects.delete(project.id);
      navigate('/projects');
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to delete project');
    }
  }

  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading project...
      </div>
    );
  }

  if (error || !project) {
    return (
      <div className="space-y-4">
        <Link
          to="/projects"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"
        >
          <ArrowLeft className="h-4 w-4" /> Back to Projects
        </Link>
        <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          {error ?? 'Project not found'}
        </div>
      </div>
    );
  }

  const activeProfile = profiles.find((p) => p.id === selectedProfile);

  return (
    <div className="space-y-6">
      <Link
        to="/projects"
        className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"
      >
        <ArrowLeft className="h-4 w-4" /> Back to Projects
      </Link>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
                {project.name}
              </h1>
              <ProjectStatusBadge status={project.status} />
            </div>
            <p className="text-sm text-slate-700">{project.objective}</p>
            {project.description && <p className="text-sm text-slate-500">{project.description}</p>}
            <p className="text-xs text-slate-400">
              Created {new Date(project.createdAt).toLocaleString()} · Updated{' '}
              {new Date(project.updatedAt).toLocaleString()}
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setShowEditModal(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <Pencil className="h-4 w-4" /> Edit
            </button>
            <button
              type="button"
              onClick={handleDeleteProject}
              className="inline-flex items-center gap-1.5 rounded-lg border border-red-200 px-3 py-1.5 text-sm font-medium text-red-600 hover:bg-red-50"
            >
              <Trash2 className="h-4 w-4" /> Delete
            </button>
          </div>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-5">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs lg:col-span-2">
          <h2 className="text-base font-semibold text-slate-900">Launch Research Run</h2>
          <p className="mt-1 text-xs text-slate-500">
            Runs discovery, web acquisition, document processing, entity resolution, claim extraction,
            and qualification scoring.
          </p>

          <form onSubmit={handleCreateRun} className="mt-4 space-y-4">
            {runError && (
              <div className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
                {runError}
              </div>
            )}

            <div>
              <label htmlFor="outcome-profile" className="block text-sm font-medium text-slate-700">
                Outcome Profile
              </label>
              <select
                id="outcome-profile"
                value={selectedProfile}
                onChange={(e) => setSelectedProfile(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-slate-900 focus:outline-none"
              >
                {profiles.map((profile) => (
                  <option key={profile.id} value={profile.id}>
                    {profile.displayName}
                  </option>
                ))}
              </select>
              {activeProfile && (
                <p className="mt-1.5 text-xs text-slate-500">{activeProfile.description}</p>
              )}
            </div>

            <div>
              <label htmlFor="run-objective" className="block text-sm font-medium text-slate-700">
                Run Objective{' '}
                <span className="font-normal text-slate-400">(optional override)</span>
              </label>
              <textarea
                id="run-objective"
                rows={3}
                maxLength={4000}
                value={runObjective}
                onChange={(e) => setRunObjective(e.target.value)}
                placeholder="Leave blank to inherit the project objective"
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-slate-900 focus:outline-none"
              />
            </div>

            <div className="flex flex-col gap-2 sm:flex-row">
              <button
                type="submit"
                disabled={runSubmitting}
                className="inline-flex flex-1 items-center justify-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
              >
                <PlayCircle className="h-4 w-4" />
                {runSubmitting ? 'Launching...' : 'Create & Run'}
              </button>
              <button
                type="button"
                disabled={runSubmitting}
                onClick={() => void createRun(false)}
                className="inline-flex items-center justify-center rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                Save as Planned
              </button>
            </div>
          </form>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs lg:col-span-3">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-base font-semibold text-slate-900">
              Research Runs ({runs.length})
            </h2>
            <button
              type="button"
              onClick={() => void loadData()}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-slate-50"
            >
              <RefreshCw className="h-3 w-3" />
              Refresh
            </button>
          </div>
          {launchedWorkflowId && (
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-900">
              <span>Pipeline started and running in the background.</span>
              <Link
                to={`/workflows/${launchedWorkflowId}`}
                className="font-semibold underline hover:text-emerald-700"
              >
                View Workflow →
              </Link>
            </div>
          )}
          {runs.length === 0 ? (
            <div className="mt-4 rounded-lg border border-dashed border-slate-200 p-8 text-center">
              <p className="text-sm text-slate-600">No runs created for this project yet.</p>
            </div>
          ) : (
            <ul className="mt-4 divide-y divide-slate-100">
              {runs.map((run) => (
                <li key={run.id} className="py-3.5">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="min-w-0 flex-1 space-y-1">
                      <p className="text-sm font-medium text-slate-900">{run.objective}</p>
                      <p className="text-xs text-slate-500">
                        Outcome: <span className="font-medium">{run.outcomeProfile}</span> · Created{' '}
                        {new Date(run.createdAt).toLocaleString()}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <RunStatusBadge status={run.status} />
                      {(run.status === 'PLANNED' || run.status === 'FAILED') && (
                        <button
                          type="button"
                          disabled={executingRunId === run.id}
                          onClick={() => void handleExecuteExisting(run.id)}
                          className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                        >
                          <Play className="h-3 w-3" />
                          {executingRunId === run.id ? 'Starting...' : 'Run Now'}
                        </button>
                      )}
                      {run.status === 'COMPLETED' && (
                        <Link
                          to="/results"
                          className="rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-medium text-emerald-700 hover:bg-emerald-100"
                        >
                          View Results
                        </Link>
                      )}
                    </div>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {showEditModal && (
        <ProjectFormModal
          project={project}
          onClose={() => setShowEditModal(false)}
          onSubmit={async (data) => {
            await api.projects.update(project.id, data);
            await loadData();
          }}
        />
      )}
    </div>
  );
}
