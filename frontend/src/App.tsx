import { useCallback, useEffect, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { api, setToken, WS_URL } from './api';
import type { Complaint, Stats, User } from './types';
import AuthPanel from './components/AuthPanel';
import MapView from './components/MapView';
import ReportForm from './components/ReportForm';
import ComplaintList from './components/ComplaintList';

function loadUser(): User | null {
  try {
    const raw = localStorage.getItem('civicpulse.user');
    const u = raw ? (JSON.parse(raw) as User) : null;
    if (u) setToken(u.token);
    return u;
  } catch {
    return null;
  }
}

export default function App() {
  const [user, setUser] = useState<User | null>(loadUser);
  const [complaints, setComplaints] = useState<Complaint[]>([]);
  const [stats, setStats] = useState<Stats | null>(null);
  const [picked, setPicked] = useState<{ lat: number; lng: number } | null>(null);
  const [live, setLive] = useState(false);
  const [error, setError] = useState('');

  const refreshStats = useCallback(() => { api.stats().then(setStats).catch(() => {}); }, []);

  useEffect(() => {
    api.complaints().then(setComplaints).catch(e => setError((e as Error).message));
    refreshStats();
  }, [refreshStats]);

  // Live updates over WebSocket (STOMP)
  useEffect(() => {
    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: 5000,
      onConnect: () => {
        setLive(true);
        client.subscribe('/topic/complaints', msg => {
          const { complaint } = JSON.parse(msg.body) as { type: string; complaint: Complaint };
          setComplaints(prev => {
            const exists = prev.some(c => c.id === complaint.id);
            return exists ? prev.map(c => (c.id === complaint.id ? complaint : c)) : [complaint, ...prev];
          });
          refreshStats();
        });
      },
      onWebSocketClose: () => setLive(false),
    });
    client.activate();
    return () => { client.deactivate(); };
  }, [refreshStats]);

  function login(u: User) {
    setToken(u.token);
    localStorage.setItem('civicpulse.user', JSON.stringify(u));
    setUser(u);
  }
  function logout() {
    setToken(null);
    localStorage.removeItem('civicpulse.user');
    setUser(null);
  }

  const open = stats?.byStatus?.OPEN ?? 0;
  const inProgress = stats?.byStatus?.IN_PROGRESS ?? 0;
  const resolved = stats?.byStatus?.RESOLVED ?? 0;

  return (
    <div className="flex h-screen flex-col">
      <header className="relative flex items-center justify-between bg-asphalt px-4 py-3 text-white">
        <div className="flex items-baseline gap-3">
          <h1 className="text-lg font-semibold">CivicPulse</h1>
          <span className="hidden text-sm text-white/60 sm:inline">Report it. Track it. Get it fixed.</span>
        </div>
        <div className="flex items-center gap-4">
          <span className="flex items-center gap-1.5 text-xs text-white/70">
            <span className={`inline-block h-2 w-2 rounded-full ${live ? 'bg-emerald-400' : 'bg-white/30'}`} />
            {live ? 'Live updates on' : 'Reconnecting…'}
          </span>
          <AuthPanel user={user} onLogin={login} onLogout={logout} />
        </div>
      </header>

      {error && (
        <div className="flex items-center justify-between bg-red-100 px-4 py-2 text-sm text-red-800">
          {error}
          <button onClick={() => setError('')} className="underline">Dismiss</button>
        </div>
      )}

      <main className="grid min-h-0 flex-1 grid-rows-[45vh_1fr] lg:grid-cols-[1fr_420px] lg:grid-rows-1">
        <div className="min-h-0"><MapView complaints={complaints} picked={picked} onPick={(lat, lng) => setPicked({ lat, lng })} /></div>
        <aside className="min-h-0 space-y-4 overflow-y-auto p-4">
          <div className="grid grid-cols-3 gap-2 text-center">
            {[['Open', open], ['In progress', inProgress], ['Resolved', resolved]].map(([label, n]) => (
              <div key={label as string} className="rounded border border-asphalt/15 bg-white p-2">
                <div className="text-xl font-semibold">{n}</div>
                <div className="text-xs text-ink/60">{label}</div>
              </div>
            ))}
          </div>
          {user
            ? <ReportForm picked={picked} onCreated={() => setPicked(null)} />
            : <p className="rounded border border-dashed border-asphalt/30 p-3 text-sm">Sign in to report an issue. Anyone can browse the map.</p>}
          <ComplaintList complaints={complaints} user={user} onError={setError} />
        </aside>
      </main>
    </div>
  );
}
