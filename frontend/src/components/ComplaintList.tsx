import { useMemo, useState } from 'react';
import { API_BASE, api } from '../api';
import type { Complaint, User } from '../types';

const STATUSES = ['OPEN', 'IN_PROGRESS', 'RESOLVED', 'REJECTED'];
const badge: Record<string, string> = {
  HIGH: 'bg-red-100 text-red-800',
  MEDIUM: 'bg-amber-100 text-amber-800',
  LOW: 'bg-teal-100 text-teal-800',
};

interface Props {
  complaints: Complaint[];
  user: User | null;
  onError: (msg: string) => void;
}

export default function ComplaintList({ complaints, user, onError }: Props) {
  const [filter, setFilter] = useState('ALL');
  const isStaff = user?.role === 'WORKER' || user?.role === 'ADMIN';
  const isAdmin = user?.role === 'ADMIN';

  const run = (p: Promise<unknown>) => p.catch(e => onError((e as Error).message));
  const shown = useMemo(
    () => (filter === 'ALL' ? complaints : complaints.filter(c => c.status === filter)),
    [complaints, filter]
  );

  if (complaints.length === 0) {
    return <p className="text-sm text-ink/60">No reports yet. Sign in, click the map, and report the first issue.</p>;
  }

  return (
    <div>
      <div className="mb-3 flex items-center gap-2 text-sm">
        <label htmlFor="status-filter" className="text-ink/70">Show</label>
        <select id="status-filter" className="rounded border p-1 text-sm" value={filter} onChange={e => setFilter(e.target.value)}>
          <option value="ALL">all reports</option>
          {STATUSES.map(s => <option key={s} value={s}>{s.toLowerCase().replace('_', ' ')}</option>)}
        </select>
        <span className="text-ink/60">{shown.length} of {complaints.length}</span>
      </div>
      <ul className="space-y-3">
        {shown.map(c => (
          <li key={c.id} className="rounded border border-asphalt/15 bg-white p-3">
            <div className="flex items-start justify-between gap-2">
              <h3 className="text-sm font-semibold">{c.title}</h3>
              <span className={`shrink-0 rounded px-2 py-0.5 text-xs font-medium ${badge[c.priority] ?? ''}`}>{c.priority.toLowerCase()}</span>
            </div>
            <p className="mt-1 text-sm text-ink/80">{c.description}</p>
            {c.photoPath && (
              <img src={`${API_BASE}/uploads/${c.photoPath}`} alt={`Photo for ${c.title}`}
                   className="mt-2 max-h-48 w-full rounded object-cover" loading="lazy" />
            )}
            <p className="mt-1 text-xs text-ink/60">
              {c.category.toLowerCase()} · {c.status.toLowerCase().replace('_', ' ')}
            </p>
            {c.duplicateOf && (
              <p className="mt-2 rounded bg-amber-50 p-2 text-xs text-amber-900">
                Possible duplicate of report #{c.duplicateOf}
                {isAdmin && c.status !== 'REJECTED' && (
                  <button className="ml-2 rounded border border-amber-700 px-2 py-0.5 font-medium"
                          onClick={() => run(api.decide(c.id, { status: 'REJECTED' }))}>
                    Close as duplicate
                  </button>
                )}
              </p>
            )}
            {c.aiCategory && (
              <p className="mt-2 rounded bg-paper p-2 text-xs">
                AI suggestion: {c.aiCategory.toLowerCase()}, {c.aiPriority?.toLowerCase()} priority
                {c.aiConfidence != null && ` (${Math.round(c.aiConfidence * 100)}% sure)`}
                {isAdmin && (
                  <button
                    className="ml-2 rounded bg-signal px-2 py-0.5 font-medium text-ink"
                    onClick={() => run(api.decide(c.id, { category: c.aiCategory!, priority: c.aiPriority! }))}
                  >
                    Approve
                  </button>
                )}
              </p>
            )}
            {isStaff && (
              <select
                className="mt-2 rounded border p-1 text-xs"
                value={c.status}
                onChange={e => run(api.setStatus(c.id, e.target.value))}
                aria-label="Change status"
              >
                {STATUSES.map(s => <option key={s} value={s}>{s.toLowerCase().replace('_', ' ')}</option>)}
              </select>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}
