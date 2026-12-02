import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Sparkles } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { AiEvaluationRecord, AiPlanRecord, AiUsageSummary, OutcomeProfile } from '../api/types';

export function AiWorkspacePage() {
  const [profiles, setProfiles] = useState<OutcomeProfile[]>([]);
  const [plans, setPlans] = useState<AiPlanRecord[]>([]);
  const [usage, setUsage] = useState<AiUsageSummary | null>(null);
  const [evaluations, setEvaluations] = useState<AiEvaluationRecord[]>([]);
  const [objective, setObjective] = useState('');
  const [outcomeProfile, setOutcomeProfile] = useState('commercial-prospecting');
  const [executeNow, setExecuteNow] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    try {
      const [profRes, plansRes, usageRes, evalRes] = await Promise.all([
        api.runs.listOutcomeProfiles(),
        api.ai.listPlans(),
        api.ai.usage(),
        api.ai.evaluations(),
      ]);
      setProfiles(profRes);
      setPlans(plansRes);
      setUsage(usageRes);
      setEvaluations(evalRes);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load AI workspace');
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handlePlan(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await api.ai.createPlan({ objective, outcomeProfile, execute: executeNow });
      setObjective('');
      await loadData();
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'AI planning failed');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900">AI Intelligence</h1>
        <p className="mt-1 text-sm text-slate-600">
          Bounded AI planning, model usage/cost observability, and grounding evaluations.
        </p>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
          <p className="text-xs text-slate-500">AI Calls</p>
          <p className="mt-1 text-xl font-semibold text-slate-900">{usage?.totalCalls ?? 0}</p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
          <p className="text-xs text-slate-500">Input Tokens</p>
          <p className="mt-1 text-xl font-semibold text-slate-900">
            {usage?.totalInputTokens ?? 0}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
          <p className="text-xs text-slate-500">Output Tokens</p>
          <p className="mt-1 text-xl font-semibold text-slate-900">
            {usage?.totalOutputTokens ?? 0}
          </p>
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
          <p className="text-xs text-slate-500">Est. Cost (USD)</p>
          <p className="mt-1 text-xl font-semibold text-slate-900">
            ${(usage?.totalEstimatedCostUsd ?? 0).toFixed(4)}
          </p>
        </div>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
          <Sparkles className="h-4 w-4 text-slate-500" />
          Generate Bounded Workflow Plan
        </h2>
        <form onSubmit={handlePlan} className="mt-4 space-y-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-medium text-slate-700">Research Objective</label>
              <input
                type="text"
                required
                minLength={4}
                value={objective}
                onChange={(e) => setObjective(e.target.value)}
                placeholder="e.g., Find regional logistics companies needing automation"
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Outcome Profile</label>
              <select
                value={outcomeProfile}
                onChange={(e) => setOutcomeProfile(e.target.value)}
                className="mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                {profiles.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.displayName}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="inline-flex items-center gap-2 text-xs text-slate-700">
              <input
                type="checkbox"
                checked={executeNow}
                onChange={(e) => setExecuteNow(e.target.checked)}
              />
              Execute validated DAG immediately
            </label>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {submitting ? 'Planning...' : 'Generate Plan'}
            </button>
          </div>
        </form>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">Recent AI Plans ({plans.length})</h2>
          {plans.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No AI plans generated yet.</p>
          ) : (
            <div className="mt-3 space-y-3">
              {plans.map((p) => (
                <div key={p.id} className="rounded-lg border border-slate-200 p-3.5 space-y-1.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="text-sm font-semibold text-slate-900">{p.objective}</span>
                    <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                      {p.status}
                    </span>
                  </div>
                  {p.rationale && <p className="text-xs text-slate-600">{p.rationale}</p>}
                  <p className="text-xs text-slate-400">
                    Model: {p.modelName} · Prompt v{p.promptVersion}
                    {p.workflowRunId && (
                      <>
                        {' · '}
                        <Link to={`/workflows/${p.workflowRunId}`} className="underline text-slate-700">
                          View Workflow
                        </Link>
                      </>
                    )}
                  </p>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">
            Evaluations ({evaluations.length})
          </h2>
          {evaluations.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">No evaluations recorded yet.</p>
          ) : (
            <div className="mt-3 space-y-2.5">
              {evaluations.map((ev) => (
                <div key={ev.id} className="rounded-lg border border-slate-200 p-3 text-xs space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-slate-800">{ev.evaluationType}</span>
                    <span
                      className={`rounded-full px-2 py-0.5 font-medium ${
                        ev.passed ? 'bg-emerald-50 text-emerald-700' : 'bg-red-50 text-red-700'
                      }`}
                    >
                      {ev.passed ? 'PASS' : 'FAIL'} · {(ev.score * 100).toFixed(0)}%
                    </span>
                  </div>
                  <p className="font-mono text-slate-500">{ev.detailsJson}</p>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
