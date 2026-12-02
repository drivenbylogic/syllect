import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, ShieldCheck } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { ClaimRecord, EntityDetail, ProvenanceType, VerificationStatus } from '../api/types';

function VerificationBadge({ status }: { status: VerificationStatus }) {
  const styles: Record<VerificationStatus, string> = {
    VERIFIED: 'bg-emerald-50 text-emerald-700',
    UNVERIFIED: 'bg-slate-100 text-slate-700',
    CONTRADICTED: 'bg-red-50 text-red-700',
    STALE: 'bg-amber-50 text-amber-800',
  };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${styles[status]}`}>
      {status}
    </span>
  );
}

export function EntityDetailPage() {
  const { entityId } = useParams<{ entityId: string }>();
  const [entity, setEntity] = useState<EntityDetail | null>(null);
  const [claims, setClaims] = useState<ClaimRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [predicate, setPredicate] = useState('industry');
  const [value, setValue] = useState('');
  const [provenanceType, setProvenanceType] = useState<ProvenanceType>('USER_PROVIDED');
  const [sourceUrl, setSourceUrl] = useState('');
  const [excerpt, setExcerpt] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    if (!entityId) return;
    setLoading(true);
    setError(null);
    try {
      const [entRes, claimsRes] = await Promise.all([
        api.entities.get(entityId),
        api.entities.claims(entityId),
      ]);
      setEntity(entRes);
      setClaims(claimsRes);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load entity');
    } finally {
      setLoading(false);
    }
  }, [entityId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleAddClaim(e: FormEvent) {
    e.preventDefault();
    if (!entityId) return;
    setSubmitting(true);
    setError(null);
    try {
      let evidenceIds: string[] | undefined;
      if (provenanceType === 'SOURCE_BACKED') {
        const ev = await api.evidence.create({
          sourceUrl: sourceUrl.trim() || undefined,
          excerpt: excerpt.trim(),
        });
        evidenceIds = [ev.id];
      }
      await api.entities.createClaim(entityId, {
        predicate,
        value,
        provenanceType,
        evidenceIds,
      });
      setValue('');
      setExcerpt('');
      await loadData();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to create claim');
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading entity...
      </div>
    );
  }

  if (!entity) {
    return (
      <div className="space-y-4">
        <Link to="/entities" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600">
          <ArrowLeft className="h-4 w-4" /> Back to Entities
        </Link>
        <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          {error ?? 'Entity not found'}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <Link to="/entities" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900">
        <ArrowLeft className="h-4 w-4" /> Back to Entities
      </Link>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
              {entity.canonicalName}
            </h1>
            <p className="text-xs text-slate-500">
              {entity.primaryDomain || 'No primary domain'}
              {entity.locationHint ? ` · ${entity.locationHint}` : ''} · Status: {entity.status}
            </p>
            {entity.aliases.length > 0 && (
              <p className="text-xs text-slate-500">
                Aliases: {entity.aliases.map((a) => a.aliasName).join(', ')}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={() => void api.entities.verify(entity.id).then(setClaims)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            <ShieldCheck className="h-4 w-4" /> Re-verify Claims
          </button>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-5">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs lg:col-span-2">
          <h2 className="text-base font-semibold text-slate-900">Add Claim</h2>
          <form onSubmit={handleAddClaim} className="mt-4 space-y-3">
            <div>
              <label className="block text-xs font-medium text-slate-700">Predicate</label>
              <input
                type="text"
                required
                value={predicate}
                onChange={(e) => setPredicate(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Value</label>
              <input
                type="text"
                required
                value={value}
                onChange={(e) => setValue(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Provenance</label>
              <select
                value={provenanceType}
                onChange={(e) => setProvenanceType(e.target.value as ProvenanceType)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
              >
                <option value="USER_PROVIDED">User-Provided</option>
                <option value="SOURCE_BACKED">Source-Backed (requires evidence)</option>
                <option value="INFERRED">Inferred</option>
              </select>
            </div>
            {provenanceType === 'SOURCE_BACKED' && (
              <>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Source URL</label>
                  <input
                    type="url"
                    required
                    value={sourceUrl}
                    onChange={(e) => setSourceUrl(e.target.value)}
                    placeholder="https://example.org/about"
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Evidence Excerpt
                  </label>
                  <textarea
                    required
                    rows={2}
                    value={excerpt}
                    onChange={(e) => setExcerpt(e.target.value)}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
                  />
                </div>
              </>
            )}
            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {submitting ? 'Saving...' : 'Record Claim'}
            </button>
          </form>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs lg:col-span-3">
          <h2 className="text-base font-semibold text-slate-900">Claims & Provenance ({claims.length})</h2>
          {claims.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No claims recorded yet.</p>
          ) : (
            <div className="mt-3 space-y-3">
              {claims.map((c) => (
                <div key={c.id} className="rounded-lg border border-slate-200 p-4 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-mono text-xs font-semibold text-slate-700">
                      {c.predicate}
                    </span>
                    <div className="flex items-center gap-2">
                      <span className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-600">
                        {c.provenanceType} · {(c.confidence * 100).toFixed(0)}%
                      </span>
                      <VerificationBadge status={c.verificationStatus} />
                    </div>
                  </div>
                  <p className="text-sm font-medium text-slate-900">{c.value}</p>
                  {c.evidence.length > 0 && (
                    <ul className="space-y-1 border-t border-slate-100 pt-2 text-xs text-slate-600">
                      {c.evidence.map((link) => (
                        <li key={link.evidence.id}>
                          <span className="font-medium">[{link.stance}]</span> “{link.evidence.excerpt}”
                          {link.evidence.sourceUrl ? ` (${link.evidence.sourceUrl})` : ''}
                          {link.evidence.locator ? ` @ ${link.evidence.locator}` : ''}
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
