import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FolderPlus, Pencil, Trash2 } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { Project, ProjectStatus } from '../api/types';
import { ProjectFormModal } from '../components/ProjectFormModal';
import { ProjectStatusBadge } from '../components/StatusBadge';

export function ProjectsPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [statusFilter, setStatusFilter] = useState<'ALL' | ProjectStatus>('ALL');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [modalProject, setModalProject] = useState<Project | null | 'create'>(null);

  const loadProjects = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.projects.list({
        status: statusFilter === 'ALL' ? undefined : statusFilter,
        page,
        size: 10,
      });
      setProjects(res.items);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load projects');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    void loadProjects();
  }, [loadProjects]);

  async function handleDelete(project: Project) {
    if (!window.confirm(`Delete project "${project.name}" and its planned runs?`)) {
      return;
    }
    try {
      await api.projects.delete(project.id);
      await loadProjects();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to delete project');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Projects</h1>
          <p className="mt-1 text-sm text-slate-600">
            Organize persistent research objectives and plan runs under each project.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setModalProject('create')}
          className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
        >
          <FolderPlus className="h-4 w-4" />
          New Project
        </button>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-lg border border-slate-200 bg-white p-1 text-xs font-medium">
          {(['ALL', 'ACTIVE', 'ARCHIVED'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => {
                setStatusFilter(tab);
                setPage(0);
              }}
              className={`rounded-md px-3 py-1.5 transition-colors ${
                statusFilter === tab
                  ? 'bg-slate-900 text-white'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              {tab === 'ALL' ? 'All' : tab === 'ACTIVE' ? 'Active' : 'Archived'}
            </button>
          ))}
        </div>
        <span className="text-xs text-slate-500">{totalElements} total</span>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading projects...
        </div>
      ) : projects.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <p className="text-sm font-medium text-slate-900">No projects found</p>
          <p className="mt-1 text-sm text-slate-500">
            Create a project to define a research objective and plan runs.
          </p>
          <button
            type="button"
            onClick={() => setModalProject('create')}
            className="mt-4 inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            <FolderPlus className="h-4 w-4" />
            Create Project
          </button>
        </div>
      ) : (
        <div className="space-y-3">
          {projects.map((project) => (
            <div
              key={project.id}
              className="flex flex-col justify-between gap-4 rounded-xl border border-slate-200 bg-white p-5 shadow-xs sm:flex-row sm:items-center"
            >
              <div className="min-w-0 flex-1 space-y-1">
                <div className="flex flex-wrap items-center gap-2.5">
                  <Link
                    to={`/projects/${project.id}`}
                    className="text-base font-semibold text-slate-900 hover:underline"
                  >
                    {project.name}
                  </Link>
                  <ProjectStatusBadge status={project.status} />
                </div>
                <p className="text-sm text-slate-700">{project.objective}</p>
                {project.description && (
                  <p className="text-xs text-slate-500">{project.description}</p>
                )}
                <p className="text-xs text-slate-400">
                  Updated {new Date(project.updatedAt).toLocaleString()}
                </p>
              </div>

              <div className="flex items-center gap-2">
                <Link
                  to={`/projects/${project.id}`}
                  className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Open
                </Link>
                <button
                  type="button"
                  onClick={() => setModalProject(project)}
                  className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 hover:text-slate-900"
                  aria-label={`Edit ${project.name}`}
                >
                  <Pencil className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => handleDelete(project)}
                  className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:border-red-200 hover:bg-red-50 hover:text-red-600"
                  aria-label={`Delete ${project.name}`}
                >
                  <Trash2 className="h-4 w-4" />
                </button>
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

      {modalProject && (
        <ProjectFormModal
          project={modalProject === 'create' ? null : modalProject}
          onClose={() => setModalProject(null)}
          onSubmit={async (data) => {
            if (modalProject === 'create') {
              await api.projects.create(data);
            } else {
              await api.projects.update(modalProject.id, data);
            }
            await loadProjects();
          }}
        />
      )}
    </div>
  );
}
