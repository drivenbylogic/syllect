import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Activity, ArrowRight, FolderKanban, PlayCircle, Plus } from 'lucide-react';
import { api } from '../api/client';
import type { HealthResponse, Project, ResearchRun } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ProjectFormModal } from '../components/ProjectFormModal';
import { ProjectStatusBadge, RunStatusBadge } from '../components/StatusBadge';

export function OverviewPage() {
  const { user } = useAuth();
  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [projects, setProjects] = useState<Project[]>([]);
  const [totalProjects, setTotalProjects] = useState(0);
  const [runs, setRuns] = useState<ResearchRun[]>([]);
  const [totalRuns, setTotalRuns] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showCreateModal, setShowCreateModal] = useState(false);

  async function loadDashboard() {
    setLoading(true);
    setError(null);
    try {
      const [healthRes, projectsRes, runsRes] = await Promise.all([
        api.health().catch(() => null),
        api.projects.list({ page: 0, size: 5 }),
        api.runs.listAll({ page: 0, size: 5 }),
      ]);
      setHealth(healthRes);
      setProjects(projectsRes.items);
      setTotalProjects(projectsRes.totalElements);
      setRuns(runsRes.items);
      setTotalRuns(runsRes.totalElements);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to load dashboard data');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadDashboard();
  }, []);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
            Welcome back, {user?.displayName}
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Manage research projects and plan runs. Automated workflow execution arrives in Phase 2.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowCreateModal(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
        >
          <Plus className="h-4 w-4" />
          New Project
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center gap-2 text-sm font-medium text-slate-600">
            <FolderKanban className="h-4 w-4 text-slate-400" />
            <span>Projects</span>
          </div>
          <p className="mt-2 text-2xl font-semibold text-slate-900">
            {loading ? '—' : totalProjects}
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center gap-2 text-sm font-medium text-slate-600">
            <PlayCircle className="h-4 w-4 text-slate-400" />
            <span>Planned Research Runs</span>
          </div>
          <p className="mt-2 text-2xl font-semibold text-slate-900">{loading ? '—' : totalRuns}</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center gap-2 text-sm font-medium text-slate-600">
            <Activity className="h-4 w-4 text-slate-400" />
            <span>Backend Health</span>
          </div>
          <div className="mt-2">
            {health ? (
              <span className="inline-flex items-center rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
                {health.status} · {health.service}
              </span>
            ) : (
              <span className="text-sm text-slate-500">{loading ? 'Checking...' : 'Unavailable'}</span>
            )}
          </div>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900">Recent Projects</h2>
            <Link
              to="/projects"
              className="inline-flex items-center gap-1 text-xs font-medium text-slate-600 hover:text-slate-900"
            >
              View all <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>
          {loading ? (
            <p className="mt-4 text-sm text-slate-500">Loading projects...</p>
          ) : projects.length === 0 ? (
            <div className="mt-4 rounded-lg border border-dashed border-slate-200 p-6 text-center">
              <p className="text-sm text-slate-600">No projects yet.</p>
              <button
                type="button"
                onClick={() => setShowCreateModal(true)}
                className="mt-2 text-sm font-medium text-slate-900 underline"
              >
                Create your first project
              </button>
            </div>
          ) : (
            <ul className="mt-4 divide-y divide-slate-100">
              {projects.map((p) => (
                <li key={p.id} className="py-3">
                  <Link
                    to={`/projects/${p.id}`}
                    className="flex items-start justify-between gap-3 hover:opacity-80"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium text-slate-900">{p.name}</p>
                      <p className="mt-0.5 line-clamp-1 text-xs text-slate-500">{p.objective}</p>
                    </div>
                    <ProjectStatusBadge status={p.status} />
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900">Recent Research Runs</h2>
            <Link
              to="/runs"
              className="inline-flex items-center gap-1 text-xs font-medium text-slate-600 hover:text-slate-900"
            >
              View all <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>
          {loading ? (
            <p className="mt-4 text-sm text-slate-500">Loading runs...</p>
          ) : runs.length === 0 ? (
            <div className="mt-4 rounded-lg border border-dashed border-slate-200 p-6 text-center">
              <p className="text-sm text-slate-600">
                No research runs yet. Open a project to plan a run.
              </p>
            </div>
          ) : (
            <ul className="mt-4 divide-y divide-slate-100">
              {runs.map((r) => (
                <li key={r.id} className="py-3">
                  <Link
                    to={`/projects/${r.projectId}`}
                    className="flex items-start justify-between gap-3 hover:opacity-80"
                  >
                    <div className="min-w-0">
                      <p className="line-clamp-1 text-sm font-medium text-slate-900">
                        {r.objective}
                      </p>
                      <p className="mt-0.5 text-xs text-slate-500">Profile: {r.outcomeProfile}</p>
                    </div>
                    <RunStatusBadge status={r.status} />
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {showCreateModal && (
        <ProjectFormModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={async (data) => {
            await api.projects.create(data);
            await loadDashboard();
          }}
        />
      )}
    </div>
  );
}
