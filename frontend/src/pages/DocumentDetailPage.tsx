import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { DocumentDetail } from '../api/types';
import { DocumentStatusBadge } from './DocumentsPage';

export function DocumentDetailPage() {
  const { documentId } = useParams<{ documentId: string }>();
  const [doc, setDoc] = useState<DocumentDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!documentId) return;
    api.documents
      .get(documentId)
      .then(setDoc)
      .catch((err: unknown) => {
        setError(err instanceof ApiError ? err.message : 'Unable to load document');
      })
      .finally(() => setLoading(false));
  }, [documentId]);

  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading document...
      </div>
    );
  }

  if (error || !doc) {
    return (
      <div className="space-y-4">
        <Link to="/documents" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600">
          <ArrowLeft className="h-4 w-4" /> Back to Documents
        </Link>
        <div className="rounded-xl border border-red-200 bg-red-50 p-6 text-sm text-red-700">
          {error ?? 'Document not found'}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <Link to="/documents" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900">
        <ArrowLeft className="h-4 w-4" /> Back to Documents
      </Link>

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs space-y-2">
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
            {doc.title || doc.id}
          </h1>
          <DocumentStatusBadge status={doc.status} />
        </div>
        <p className="text-xs text-slate-500">
          MIME: <span className="font-mono">{doc.detectedMimeType}</span> · Processor v
          {doc.processingVersion} · {doc.sectionCount} section(s) · {doc.normalizedCharCount} chars
          {doc.pageCount ? ` · ${doc.pageCount} page(s)` : ''}
          {doc.language ? ` · lang=${doc.language}` : ''}
        </p>
        {doc.failureReason && (
          <p className="rounded bg-red-50 px-3 py-2 text-xs text-red-700">{doc.failureReason}</p>
        )}
      </div>

      {Object.keys(doc.extractedData).length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">Structured Extraction</h2>
          <pre className="mt-3 overflow-x-auto rounded-lg bg-slate-50 p-3 font-mono text-xs text-slate-800">
            {JSON.stringify(doc.extractedData, null, 2)}
          </pre>
        </section>
      )}

      {doc.normalizedTextPreview && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
          <h2 className="text-base font-semibold text-slate-900">Normalized Text Preview</h2>
          <p className="mt-3 whitespace-pre-wrap text-sm text-slate-700">
            {doc.normalizedTextPreview}
          </p>
        </section>
      )}

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
        <h2 className="text-base font-semibold text-slate-900">
          Sections & Locators ({doc.sections.length})
        </h2>
        {doc.sections.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No normalized sections stored.</p>
        ) : (
          <div className="mt-3 space-y-3">
            {doc.sections.map((sec) => (
              <div key={sec.id} className="rounded-lg border border-slate-200 p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-medium text-slate-900">
                    {sec.heading || `Section ${sec.sectionIndex}`}
                  </span>
                  <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-600">
                    {sec.locator} · {sec.charCount} chars
                  </span>
                </div>
                <p className="mt-2 whitespace-pre-wrap text-xs text-slate-700">
                  {sec.normalizedText}
                </p>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
