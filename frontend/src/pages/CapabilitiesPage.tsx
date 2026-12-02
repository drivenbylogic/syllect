import { useEffect, useState } from 'react';
import { Cpu } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { CapabilityDescriptor } from '../api/types';

export function CapabilitiesPage() {
  const [capabilities, setCapabilities] = useState<CapabilityDescriptor[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.capabilities
      .list()
      .then(setCapabilities)
      .catch((err: unknown) => {
        setError(err instanceof ApiError ? err.message : 'Unable to load capabilities');
      })
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Capabilities</h1>
        <p className="mt-1 text-sm text-slate-600">
          Registered capability contracts available to the workflow engine.
        </p>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Loading capabilities...
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {capabilities.map((cap) => (
            <div key={cap.id} className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Cpu className="h-4 w-4 text-slate-500" />
                  <span className="font-mono text-sm font-semibold text-slate-900">{cap.id}</span>
                </div>
                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600">
                  v{cap.version}
                </span>
              </div>
              <p className="mt-2 text-sm text-slate-600">{cap.description}</p>
              <p className="mt-2 text-xs text-slate-400">
                Timeout: {cap.defaultTimeoutSeconds}s · Default retries: {cap.defaultMaxRetries}
              </p>
              {cap.inputSchema.length > 0 && (
                <div className="mt-3 border-t border-slate-100 pt-3">
                  <p className="text-xs font-medium text-slate-700">Inputs</p>
                  <ul className="mt-1 space-y-1 text-xs text-slate-500">
                    {cap.inputSchema.map((field) => (
                      <li key={field.name}>
                        <span className="font-mono text-slate-700">{field.name}</span> ({field.type}
                        {field.required ? ', required' : ''}) — {field.description}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
