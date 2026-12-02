import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { QualificationResultDetail, ReviewStatus } from '../api/types';
import { QualBadge } from './ResultsPage';

export function ResultDetailPage() {
  const { resultId } = useParams<{ resultId: string }>();
  const [detail, setDetail] = useState<QualificationResultDetail | null>(null);
  const [reviewStatus, setReviewStatus] = useState<ReviewStatus>('ACCEPTED');
  const [notes, setNotes] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (!resultId) return;
    setLoading(true);
    try {
      const res = await api.results.get(resultId);
      setDetail(res);
      setReviewStatus(res.reviewStatus);
      setNotes(res.reviewNotes ?? '');
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load result');
    } finally {
      setLoading(false);
    }
  }, [resultId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleReview(e: FormEvent) {
    e.preventDefault();
    if (!resultId) return;
    setSubmitting(true);
    try {
      const updated = await api.results.review(resultId, { reviewStatus, notes });
      setDetail(updated);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to save review');
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading qualification breakdown...
      </div>
    );
  }

  if (!detail) {
    return (
      <div className="space-y-4">
        <Link to="/results" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600">
          <ArrowLeft className="h-4 w-4" /> Back to Results
        </Link>
        <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          {error ?? 'Result not found'}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <Link to="/results" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900">
        <ArrowLeft className="h-4 w-4" /> Back to Results
      </Link>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
                {detail.entityName}
              </h1>
              <QualBadge status={detail.qualificationStatus} />
            </div>
            <p className="text-xs text-slate-500">
              {detail.primaryDomain || 'No domain'} · {detail.outcomeModuleId} · Score v
              {detail.scoreVersion} ·{' '}
              <Link to={`/entities/${detail.entityId}`} className="underline text-slate-700">
                View Entity & Claims
              </Link>
            </p>
          </div>
          <div className="text-right">
            <p className="text-3xl font-bold text-slate-900">
              {(detail.totalScore * 100).toFixed(0)}%
            </p>
            <p className="text-xs text-slate-500">Review: {detail.reviewStatus}</p>
          </div>
        </div>

        {detail.exclusionReasons.length > 0 && (
          <div className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-xs text-red-700">
            <strong>Exclusion Reasons:</strong> {detail.exclusionReasons.join('; ')}
          </div>
        )}
        {detail.uncertaintyNotes.length > 0 && (
          <div className="mt-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
            <strong>Uncertainty:</strong> {detail.uncertaintyNotes.join('; ')}
          </div>
        )}
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <h2 className="text-base font-semibold text-slate-900">Score Breakdown</h2>
        <div className="mt-4 space-y-3">
          {detail.scoreBreakdown.map((factor) => {
            const pct = factor.maxScore > 0 ? (factor.earnedScore / factor.maxScore) * 100 : 0;
            return (
              <div key={factor.criterion} className="rounded-lg border border-slate-200 p-4 space-y-2">
                <div className="flex items-center justify-between text-sm">
                  <span className="font-mono font-semibold text-slate-900">{factor.criterion}</span>
                  <span className="text-xs font-medium text-slate-700">
                    {factor.earnedScore.toFixed(2)} / {factor.maxScore.toFixed(2)}
                    {factor.missingData ? ' (Missing Data)' : ''}
                  </span>
                </div>
                <div className="h-2 w-full rounded-full bg-slate-100">
                  <div
                    className="h-2 rounded-full bg-slate-900"
                    style={{ width: `${Math.min(100, pct)}%` }}
                  />
                </div>
                <p className="text-xs text-slate-600">{factor.rationale}</p>
              </div>
            );
          })}
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs space-y-3">
          <h2 className="text-base font-semibold text-slate-900">
            Observations ({detail.observations.length})
          </h2>
          {detail.observations.map((obs) => (
            <div key={obs.claimId} className="rounded border border-slate-100 bg-slate-50 p-3 text-xs">
              <span className="font-mono font-semibold text-slate-700">{obs.predicate}:</span>{' '}
              <span className="text-slate-900">{obs.value}</span>{' '}
              <span className="text-slate-500">({obs.verificationStatus})</span>
            </div>
          ))}
          <div className="pt-2 text-xs text-slate-600 space-y-1">
            <p>
              <strong>Inferences:</strong> {detail.inferences.join(' ')}
            </p>
            <p>
              <strong>Recommendations:</strong> {detail.recommendations.join(' ')}
            </p>
          </div>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
          <h2 className="text-base font-semibold text-slate-900">Operator Review</h2>
          <form onSubmit={handleReview} className="space-y-3">
            <div>
              <label className="block text-xs font-medium text-slate-700">Decision</label>
              <select
                value={reviewStatus}
                onChange={(e) => setReviewStatus(e.target.value as ReviewStatus)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="PENDING">Pending</option>
                <option value="ACCEPTED">Accepted</option>
                <option value="REJECTED">Rejected</option>
                <option value="CONTACTED">Marked Contacted</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Notes</label>
              <textarea
                rows={3}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {submitting ? 'Saving...' : 'Save Review'}
            </button>
          </form>

          {detail.auditTrail.length > 0 && (
            <div className="border-t border-slate-100 pt-3">
              <p className="text-xs font-semibold text-slate-700">Review Audit Trail</p>
              <ul className="mt-2 space-y-1.5 text-xs text-slate-500">
                {detail.auditTrail.map((a) => (
                  <li key={a.id}>
                    {a.previousReviewStatus} → <strong>{a.newReviewStatus}</strong>
                    {a.notes ? ` — "${a.notes}"` : ''} ({new Date(a.createdAt).toLocaleString()})
                  </li>
                ))}
              </ul>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
