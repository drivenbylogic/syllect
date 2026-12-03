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
  const config: Record<ResearchRunStatus, { label: string; styles: string }> = {
    PLANNED: {
      label: 'Planned',
      styles: 'bg-amber-50 text-amber-800 ring-amber-600/20',
    },
    RUNNING: {
      label: 'Running',
      styles: 'bg-blue-50 text-blue-700 ring-blue-600/20',
    },
    COMPLETED: {
      label: 'Completed',
      styles: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
    },
    FAILED: {
      label: 'Failed',
      styles: 'bg-red-50 text-red-700 ring-red-600/20',
    },
  };

  const { label, styles } = config[status] ?? config.PLANNED;

  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${styles}`}
    >
      {label}
    </span>
  );
}
