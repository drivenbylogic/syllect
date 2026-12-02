import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Building2, Check, GitMerge, Plus, X } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { EntitySummary, MergeCandidate } from '../api/types';

export function EntitiesPage() {
  const [entities, setEntities] = useState<EntitySummary[]>([]);
  const [candidates, setCandidates] = useState<MergeCandidate[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('');
  const [domain, setDomain] = useState('');
  const [location, setLocation] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [entRes, candRes] = await Promise.all([
        api.entities.list({ page: 0, size: 25 }),
        api.entities.candidates(),
      ]);
      setEntities(entRes.items);
      setCandidates(candRes);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load entities');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await api.entities.create({
        canonicalName: name,
        primaryDomain: domain.trim() || undefined,
        locationHint: location.trim() || undefined,
      });
      setName('');
      setDomain('');
      setLocation('');
      setShowCreate(false);
      await loadData();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to create entity');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Entities</h1>
          <p className="mt-1 text-sm text-slate-600">
            Resolved organizations, duplicate merge candidates, and evidence-backed claims.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowCreate(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
        >
          <Plus className="h-4 w-4" />
          New Organization
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {candidates.length > 0 && (
        <section className="rounded-xl border border-amber-200 bg-amber-50 p-5 space-y-3">
          <div className="flex items-center gap-2 text-sm font-semibold text-amber-900">
            <GitMerge className="h-4 w-4" />
            <span>Pending Duplicate Candidates ({candidates.length})</span>
          </div>
          <div className="space-y-2">
            {candidates.map((c) => (
              <div
                key={c.id}
                className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-white p-3 text-xs shadow-xs"
              >
                <div>
                  <p className="font-medium text-slate-900">
                    Match score: {(c.matchScore * 100).toFixed(0)}% ({c.matchReasons.join(', ')})
                  </p>
                  <p className="font-mono text-slate-500">
                    {c.sourceEntityId} → {c.targetEntityId}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      void api.entities
                        .merge(c.sourceEntityId, c.targetEntityId, 'Reviewed in UI')
                        .then(loadData)
                    }
                    className="inline-flex items-center gap-1 rounded bg-slate-900 px-2.5 py-1 font-medium text-white hover:bg-slate-800"
                  >
                    <Check className="h-3.5 w-3.5" /> Merge
                  </button>
                  <button
                    type="button"
                    onClick={() => void api.entities.rejectCandidate(c.id).then(loadData)}
                    className="rounded border border-slate-300 px-2.5 py-1 font-medium text-slate-700 hover:bg-slate-50"
                  >
                    Dismiss
                  </button>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading entities...
        </div>
      ) : entities.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <Building2 className="mx-auto h-8 w-8 text-slate-400" />
          <p className="mt-2 text-sm font-medium text-slate-900">No organizations yet</p>
          <p className="mt-1 text-sm text-slate-500">
            Create an organization or run <span className="font-mono">entity.resolve</span> in a
            workflow.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {entities.map((ent) => (
            <Link
              key={ent.id}
              to={`/entities/${ent.id}`}
              className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-slate-300 sm:flex-row sm:items-center"
            >
              <div className="space-y-1">
                <p className="text-base font-semibold text-slate-900">{ent.canonicalName}</p>
                <p className="text-xs text-slate-500">
                  {ent.primaryDomain || 'No domain'}
                  {ent.locationHint ? ` · ${ent.locationHint}` : ''} · Normalized:{' '}
                  <span className="font-mono">{ent.normalizedName}</span>
                </p>
              </div>
              <span className="text-xs font-medium text-slate-600">Explore Claims & Evidence →</span>
            </Link>
          ))}
        </div>
      )}

      {showCreate && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-slate-900">New Organization</h2>
              <button
                type="button"
                onClick={() => setShowCreate(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleCreate} className="mt-4 space-y-4">
              <div>
                <label className="block text-sm font-medium text-slate-700">Name</label>
                <input
                  type="text"
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Acme Logistics Inc."
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">Primary Domain</label>
                <input
                  type="text"
                  value={domain}
                  onChange={(e) => setDomain(e.target.value)}
                  placeholder="acme.example"
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">Location Hint</label>
                <input
                  type="text"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  placeholder="Chicago, US"
                  className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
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
                  {submitting ? 'Creating...' : 'Create'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
