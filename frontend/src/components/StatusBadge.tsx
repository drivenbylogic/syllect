import type { ProjectStatus, ResearchRunStatus } from '../api/types';

export function ProjectStatusBadge({ status }: { status: ProjectStatus }) {
  const styles =
    status === 'ACTIVE'
      ? 'bg-emerald-50 text-emerald-700 ring-emerald-600/20'
      : 'bg-slate-100 text-slate-600 ring-slate-500/20';

  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${styles}`}
    >
      {status === 'ACTIVE' ? 'Active' : 'Archived'}
    </span>
  );
}

export function RunStatusBadge({ status }: { status: ResearchRunStatus }) {
  return (
    <span
      title="Execution engine is scheduled for Phase 2"
      className="inline-flex items-center rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-medium text-amber-800 ring-1 ring-inset ring-amber-600/20"
    >
      {status === 'PLANNED' ? 'Planned (Not Executed)' : status}
    </span>
  );
}
