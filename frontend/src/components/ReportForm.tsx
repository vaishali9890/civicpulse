import { useState } from 'react';
import { api } from '../api';

interface Props {
  picked: { lat: number; lng: number } | null;
  onCreated: () => void;
}

export default function ReportForm({ picked, onCreated }: Props) {
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [fileKey, setFileKey] = useState(0);   // changing the key clears the file input
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit() {
    if (!picked) { setError('Click the map to mark where the problem is.'); return; }
    setBusy(true);
    setError('');
    try {
      const created = await api.create(title, description, picked.lat, picked.lng);
      if (file) {
        try {
          await api.uploadPhoto(created.id, file);
        } catch (e) {
          setError(`Report sent, but the photo was not saved: ${(e as Error).message}`);
        }
      }
      setTitle('');
      setDescription('');
      setFile(null);
      setFileKey(k => k + 1);
      onCreated();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="rounded border border-asphalt/15 bg-white p-4">
      <h2 className="mb-2 font-semibold">Report an issue</h2>
      <input className="mb-2 w-full rounded border p-2 text-sm" placeholder="What is wrong? e.g. Deep pothole near bus stop"
             value={title} onChange={e => setTitle(e.target.value)} />
      <textarea className="mb-2 w-full rounded border p-2 text-sm" rows={3} placeholder="Add details so the team can find and fix it"
                value={description} onChange={e => setDescription(e.target.value)} />
      <label className="mb-2 block text-xs text-ink/70">
        Photo (optional, JPEG/PNG/WebP, max 5 MB)
        <input key={fileKey} type="file" accept="image/jpeg,image/png,image/webp" className="mt-1 block w-full text-sm"
               onChange={e => setFile(e.target.files?.[0] ?? null)} />
      </label>
      <p className="mb-2 text-xs text-ink/60">
        {picked ? `Location set: ${picked.lat.toFixed(5)}, ${picked.lng.toFixed(5)}` : 'Click the map to set the location.'}
      </p>
      {error && <p className="mb-2 text-sm text-red-700">{error}</p>}
      <button onClick={submit} disabled={busy || !title || !description}
              className="w-full rounded bg-road py-2 text-sm font-medium text-white disabled:opacity-50">
        {busy ? 'Sending…' : 'Submit report'}
      </button>
    </section>
  );
}
