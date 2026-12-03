import { useState } from 'react';
import { api } from '../api';
import type { User } from '../types';

interface Props {
  user: User | null;
  onLogin: (u: User) => void;
  onLogout: () => void;
}

export default function AuthPanel({ user, onLogin, onLogout }: Props) {
  const [open, setOpen] = useState(false);
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');

  if (user) {
    return (
      <div className="flex items-center gap-3 text-sm">
        <span>{user.name} <span className="text-white/60">({user.role.toLowerCase()})</span></span>
        <button onClick={onLogout} className="rounded border border-white/40 px-3 py-1 hover:bg-white/10">Sign out</button>
      </div>
    );
  }

  async function submit() {
    setError('');
    try {
      const u = mode === 'login' ? await api.login(email, password) : await api.register(name, email, password);
      onLogin(u);
      setOpen(false);
    } catch (e) {
      setError((e as Error).message);
    }
  }

  if (!open) {
    return <button onClick={() => setOpen(true)} className="rounded bg-signal px-4 py-1.5 text-sm font-medium text-ink">Sign in</button>;
  }

  return (
    <div className="absolute right-4 top-14 z-[1000] w-72 rounded bg-white p-4 text-ink shadow-lg">
      <div className="mb-3 flex gap-4 text-sm font-medium">
        <button className={mode === 'login' ? 'underline' : 'text-ink/60'} onClick={() => setMode('login')}>Sign in</button>
        <button className={mode === 'register' ? 'underline' : 'text-ink/60'} onClick={() => setMode('register')}>Create account</button>
      </div>
      {mode === 'register' && (
        <input className="mb-2 w-full rounded border p-2 text-sm" placeholder="Full name" value={name} onChange={e => setName(e.target.value)} />
      )}
      <input className="mb-2 w-full rounded border p-2 text-sm" placeholder="Email" value={email} onChange={e => setEmail(e.target.value)} />
      <input className="mb-2 w-full rounded border p-2 text-sm" placeholder="Password" type="password" value={password} onChange={e => setPassword(e.target.value)} />
      {error && <p className="mb-2 text-sm text-red-700">{error}</p>}
      <div className="flex gap-2">
        <button onClick={submit} className="flex-1 rounded bg-road py-2 text-sm font-medium text-white">
          {mode === 'login' ? 'Sign in' : 'Create account'}
        </button>
        <button onClick={() => setOpen(false)} className="rounded border px-3 text-sm">Cancel</button>
      </div>
      <p className="mt-3 text-xs text-ink/60">Demo staff: admin@civicpulse.dev / admin123, worker@civicpulse.dev / worker123</p>
    </div>
  );
}
