import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Layers, Play } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { OutcomeModuleDescriptor, OutcomeResultRecord } from '../api/types';

export function OutcomeModulesPage() {
  const navigate = useNavigate();
  const [modules, setModules] = useState<OutcomeModuleDescriptor[]>([]);
  const [results, setResults] = useState<OutcomeResultRecord[]>([]);
  const [selectedModuleId, setSelectedModuleId] = useState('commercial-prospecting');
  const [objective, setObjective] = useState('');
  const [inputsByKey, setInputsByKey] = useState<Record<string, string>>({});
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    try {
      const [mods, res] = await Promise.all([
        api.outcomes.listModules(),
        api.outcomes.listResults({ page: 0, size: 15 }),
      ]);
      setModules(mods);
      setResults(res.items);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Unable to load outcome modules');
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const activeModule = modules.find((m) => m.id === selectedModuleId) ?? modules[0];

  async function handleStart(e: FormEvent) {
    e.preventDefault();
    if (!activeModule) return;
    setSubmitting(true);
    setError(null);
    try {
      const cleanedInputs: Record<string, unknown> = {};
      for (const field of activeModule.inputSchema) {
        const val = inputsByKey[field.name]?.trim();
        if (val) cleanedInputs[field.name] = val;
      }
      const run = await api.outcomes.startWorkflow(activeModule.id, {
        objective,
        inputs: cleanedInputs,
      });
      navigate(`/workflows/${run.id}`);
    } catch (err: unknown) {
      setError(err instanceof ApiError ? err.message : 'Failed to start outcome workflow');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Outcome Modules</h1>
        <p className="mt-1 text-sm text-slate-600">
          Pluggable outcome contracts built on top of core discovery, processing, and evidence
          capabilities.
        </p>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="grid gap-4 md:grid-cols-3">
        {modules.map((mod) => (
          <button
            key={mod.id}
            type="button"
            onClick={() => {
              setSelectedModuleId(mod.id);
              setInputsByKey({});
            }}
            className={`rounded-xl border p-5 text-left shadow-xs transition ${
              activeModule?.id === mod.id
                ? 'border-slate-900 bg-white ring-1 ring-slate-900'
                : 'border-slate-200 bg-white hover:border-slate-300'
            }`}
          >
            <div className="flex items-center justify-between gap-2">
              <span className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                <Layers className="h-4 w-4 text-slate-500" />
                {mod.displayName}
              </span>
              <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-600">
                v{mod.version}
              </span>
            </div>
            <p className="mt-2 text-xs text-slate-600">{mod.description}</p>
          </button>
        ))}
      </div>

      {activeModule && (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">
            Launch {activeModule.displayName} Workflow
          </h2>
          <p className="mt-1 text-xs text-slate-500">{activeModule.promptFocus}</p>

          <form onSubmit={handleStart} className="mt-4 space-y-4">
            <div>
              <label className="block text-xs font-medium text-slate-700">Objective</label>
              <input
                type="text"
                required
                value={objective}
                onChange={(e) => setObjective(e.target.value)}
                placeholder="Describe the research or prospecting objective..."
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              {activeModule.inputSchema.map((field) => (
                <div key={field.name}>
                  <label className="block text-xs font-medium text-slate-700">
                    {field.name}{' '}
                    {field.required ? (
                      <span className="text-red-600">*</span>
                    ) : (
                      <span className="text-slate-400">(optional)</span>
                    )}
                  </label>
                  <input
                    type="text"
                    required={field.required}
                    value={inputsByKey[field.name] ?? ''}
                    onChange={(e) =>
                      setInputsByKey((prev) => ({ ...prev, [field.name]: e.target.value }))
                    }
                    placeholder={field.description}
                    className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              ))}
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              {submitting ? 'Launching...' : 'Run Outcome Workflow'}
            </button>
          </form>
        </section>
      )}

      {results.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">
            Recent Outcome Evaluations ({results.length})
          </h2>
          <div className="mt-3 space-y-3">
            {results.map((r) => (
              <div key={r.id} className="rounded-lg border border-slate-200 p-4 space-y-1.5 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-mono font-semibold text-slate-900">
                    {r.outcomeModuleId}@{r.outcomeModuleVersion}
                  </span>
                  <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-800">
                    {r.qualificationLabel} · {(r.score * 100).toFixed(0)}%
                  </span>
                </div>
                <p className="text-slate-600">
                  Observations: {r.observations.length} · Evidence links: {r.evidenceIds.length}
                </p>
                {r.recommendations.length > 0 && (
                  <p className="text-slate-700">Recommendation: {r.recommendations[0]}</p>
                )}
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
