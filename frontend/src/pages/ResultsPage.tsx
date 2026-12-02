import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, Download, Search } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type {
  QualificationResultSummary,
  QualificationStatus,
  ReviewStatus,
} from '../api/types';

export function QualBadge({ status }: { status: QualificationStatus }) {
  const styles: Record<QualificationStatus, string> = {
    QUALIFIED: 'bg-emerald-50 text-emerald-700',
    NEEDS_REVIEW: 'bg-amber-50 text-amber-800',
    EXCLUDED: 'bg-red-50 text-red-700',
    INSUFFICIENT_DATA: 'bg-slate-100 text-slate-600',
  };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}>
      {status}
    </span>
  );
}

export function ResultsPage() {
  const [results, setResults] = useState<QualificationResultSummary[]>([]);
  const [qualFilter, setQualFilter] = useState<'ALL' | QualificationStatus>('ALL');
  const [reviewFilter, setReviewFilter] = useState<'ALL' | ReviewStatus>('ALL');
  const [search, setSearch] = useState('');
  const [sortBy, setSortBy] = useState('score');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadResults = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.results.list({
        qualificationStatus: qualFilter === 'ALL' ? undefined : qualFilter,
        reviewStatus: reviewFilter === 'ALL' ? undefined : reviewFilter,
        search: search.trim() || undefined,
        sortBy,
        page,
        size: 15,
      });
      setResults(res.items);
      setTotalPages(res.totalPages);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load results');
    } finally {
      setLoading(false);
    }
  }, [qualFilter, reviewFilter, search, sortBy, page]);

  useEffect(() => {
    void loadResults();
  }, [loadResults]);

  const exportParams = new URLSearchParams();
  if (qualFilter !== 'ALL') exportParams.set('qualificationStatus', qualFilter);
  if (reviewFilter !== 'ALL') exportParams.set('reviewStatus', reviewFilter);
  if (search.trim()) exportParams.set('search', search.trim());
  exportParams.set('sortBy', sortBy);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Results</h1>
          <p className="mt-1 text-sm text-slate-600">
            Explainable qualification scores, review status, and CSV/JSON exports.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <a
            href={`/api/results/export.csv?${exportParams.toString()}`}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-3.5 w-3.5" /> Export CSV
          </a>
          <a
            href={`/api/results/export.json?${exportParams.toString()}`}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-3.5 w-3.5" /> Export JSON
          </a>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
        <div className="relative flex-1 min-w-48">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search entity name or domain..."
            className="w-full rounded-lg border border-slate-300 pl-9 pr-3 py-1.5 text-sm"
          />
        </div>
        <select
          value={qualFilter}
          onChange={(e) => {
            setQualFilter(e.target.value as 'ALL' | QualificationStatus);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
        >
          <option value="ALL">All Qualification</option>
          <option value="QUALIFIED">Qualified</option>
          <option value="NEEDS_REVIEW">Needs Review</option>
          <option value="EXCLUDED">Excluded</option>
          <option value="INSUFFICIENT_DATA">Insufficient Data</option>
        </select>
        <select
          value={reviewFilter}
          onChange={(e) => {
            setReviewFilter(e.target.value as 'ALL' | ReviewStatus);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
        >
          <option value="ALL">All Reviews</option>
          <option value="PENDING">Pending</option>
          <option value="ACCEPTED">Accepted</option>
          <option value="REJECTED">Rejected</option>
          <option value="CONTACTED">Contacted</option>
        </select>
        <select
          value={sortBy}
          onChange={(e) => setSortBy(e.target.value)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
        >
          <option value="score">Sort: Highest Score</option>
          <option value="updatedAt">Sort: Recently Updated</option>
        </select>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading qualification results...
        </div>
      ) : results.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <Award className="mx-auto h-8 w-8 text-slate-400" />
          <p className="mt-2 text-sm font-medium text-slate-900">No qualification results yet</p>
          <p className="mt-1 text-sm text-slate-500">
            Qualify an organization entity against an outcome module to inspect score breakdowns.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {results.map((r) => (
            <Link
              key={r.id}
              to={`/results/${r.id}`}
              className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-slate-300 sm:flex-row sm:items-center"
            >
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="text-base font-semibold text-slate-900">{r.entityName}</span>
                  <QualBadge status={r.qualificationStatus} />
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600">
                    Review: {r.reviewStatus}
                  </span>
                </div>
                <p className="text-xs text-slate-500">
                  {r.primaryDomain || 'No domain'} · {r.outcomeModuleId} · Score v{r.scoreVersion}
                </p>
              </div>
              <div className="flex items-center gap-4">
                <div className="text-right">
                  <p className="text-lg font-bold text-slate-900">
                    {(r.totalScore * 100).toFixed(0)}%
                  </p>
                  <p className="text-xs text-slate-400">Weighted score</p>
                </div>
                <span className="text-xs font-medium text-slate-600">Breakdown →</span>
              </div>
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
    </div>
  );
}
