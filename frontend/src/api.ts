import type { Complaint, Stats, User } from './types';

const BASE: string = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';
export const API_BASE = BASE;
export const WS_URL = BASE.replace(/^http/, 'ws') + '/ws';

let token: string | null = null;
export const setToken = (t: string | null) => { token = t; };

async function req<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(BASE + path, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const body = await res.json();
      message = body.message || body.error || message;
    } catch { /* no json body */ }
    throw new Error(message);
  }
  return res.json() as Promise<T>;
}

const send = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });

export const api = {
  login: (email: string, password: string) => req<User>('/api/auth/login', send('POST', { email, password })),
  register: (name: string, email: string, password: string) =>
    req<User>('/api/auth/register', send('POST', { name, email, password })),
  complaints: () => req<Complaint[]>('/api/complaints'),
  stats: () => req<Stats>('/api/complaints/stats'),
  create: (title: string, description: string, lat: number, lng: number) =>
    req<Complaint>('/api/complaints', send('POST', { title, description, lat, lng })),
  uploadPhoto: async (id: number, file: File): Promise<Complaint> => {
    const form = new FormData();
    form.append('file', file);
    const res = await fetch(`${BASE}/api/complaints/${id}/photo`, {
      method: 'POST',
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      body: form,
    });
    if (!res.ok) {
      let message = `Photo upload failed (${res.status})`;
      try { message = (await res.json()).message || message; } catch { /* no json body */ }
      throw new Error(message);
    }
    return res.json() as Promise<Complaint>;
  },
  setStatus: (id: number, status: string) =>
    req<Complaint>(`/api/complaints/${id}/status`, send('PATCH', { status })),
  decide: (id: number, body: { category?: string; priority?: string; status?: string }) =>
    req<Complaint>(`/api/complaints/${id}/decision`, send('PATCH', body)),
};
