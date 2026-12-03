import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ExternalLink, Globe, Play } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { SourceRecord, SourceStatus } from '../api/types';

export function SourceStatusBadge({ status }: { status: SourceStatus }) {
  const styles: Record<SourceStatus, string> = {
    DISCOVERED: 'bg-sky-50 text-sky-700',
    ACQUIRED: 'bg-emerald-50 text-emerald-700',
    BLOCKED: 'bg-amber-50 text-amber-800',
    FAILED: 'bg-red-50 text-red-700',
    SKIPPED: 'bg-slate-100 text-slate-500',
  };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}>
      {status}
    </span>
  );
}

export function SourcesPage() {
  const [sources, setSources] = useState<SourceRecord[]>([]);
  const [statusFilter, setStatusFilter] = useState<'ALL' | SourceStatus>('ALL');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [processingId, setProcessingId] = useState<string | null>(null);
  const [processMessage, setProcessMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleProcessSource(sourceId: string) {
    setProcessingId(sourceId);
    setError(null);
    setProcessMessage(null);
    try {
      const res = await api.sources.process(sourceId);
      if (res.status === 'PROCESSED') {
        setProcessMessage(
          'Source processed into Document, Entity, Claims, and Qualification Result.',
        );
      } else {
        setError('Source could not be extracted into a processed document.');
      }
      await loadSources();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to process source');
    } finally {
      setProcessingId(null);
    }
  }

  const loadSources = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.sources.list({
        status: statusFilter === 'ALL' ? undefined : statusFilter,
        page,
        size: 15,
      });
      setSources(res.items);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load sources');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    void loadSources();
  }, [loadSources]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Sources</h1>
          <p className="mt-1 text-sm text-slate-600">
            Discovered candidate URLs and policy-controlled HTTP/browser acquisition outcomes.
          </p>
        </div>
        <span className="text-xs text-slate-500">{totalElements} total</span>
      </div>

      <div className="inline-flex flex-wrap rounded-lg border border-slate-200 bg-white p-1 text-xs font-medium">
        {(['ALL', 'DISCOVERED', 'ACQUIRED', 'BLOCKED', 'FAILED'] as const).map((tab) => (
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
            {tab === 'ALL' ? 'All' : tab}
          </button>
        ))}
      </div>

      {processMessage && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-900">
          <span>{processMessage}</span>
          <div className="flex items-center gap-3 font-semibold underline">
            <Link to="/documents">Documents</Link>
            <Link to="/entities">Entities</Link>
            <Link to="/results">Results</Link>
          </div>
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading sources...
        </div>
      ) : sources.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <Globe className="mx-auto h-8 w-8 text-slate-400" />
          <p className="mt-2 text-sm font-medium text-slate-900">No sources recorded yet</p>
          <p className="mt-1 text-sm text-slate-500">
            Run a workflow using <span className="font-mono">acquisition.search</span> or{' '}
            <span className="font-mono">acquisition.fetch</span> to populate sources.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {sources.map((src) => (
            <div
              key={src.id}
              className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs space-y-2"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold text-slate-900">
                    {src.title || src.url}
                  </p>
                  <a
                    href={src.url}
                    target="_blank"
                    rel="noreferrer"
                    className="mt-0.5 inline-flex items-center gap-1 break-all text-xs text-slate-500 hover:text-slate-800"
                  >
                    {src.url}
                    <ExternalLink className="h-3 w-3 shrink-0" />
                  </a>
                </div>
                <div className="flex items-center gap-2">
                  <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-600">
                    {src.acquisitionMethod}
                  </span>
                  <SourceStatusBadge status={src.status} />
                  {(src.status === 'DISCOVERED' || src.status === 'FAILED') && (
                    <button
                      type="button"
                      disabled={processingId === src.id}
                      onClick={() => void handleProcessSource(src.id)}
                      className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                    >
                      <Play className="h-3 w-3" />
                      {processingId === src.id ? 'Processing...' : 'Process Source'}
                    </button>
                  )}
                </div>
              </div>

              {src.textExcerpt && (
                <p className="line-clamp-2 text-xs text-slate-600">{src.textExcerpt}</p>
              )}

              {src.failureReason && (
                <p className="rounded bg-red-50 px-2.5 py-1 text-xs text-red-700">
                  {src.failureReason}
                </p>
              )}

              <p className="text-xs text-slate-400">
                Domain: {src.domain}
                {src.httpStatus ? ` · HTTP ${src.httpStatus}` : ''}
                {src.contentHash ? ` · SHA-256 ${src.contentHash.slice(0, 12)}…` : ''}
                {src.retrievedAt ? ` · Retrieved ${new Date(src.retrievedAt).toLocaleString()}` : ''}
              </p>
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
