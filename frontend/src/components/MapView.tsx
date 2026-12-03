import { CircleMarker, MapContainer, Popup, TileLayer, useMapEvents } from 'react-leaflet';
import type { Complaint } from '../types';

const PRIORITY_COLOR: Record<string, string> = { HIGH: '#b91c1c', MEDIUM: '#d97706', LOW: '#0f766e' };

function ClickCapture({ onPick }: { onPick: (lat: number, lng: number) => void }) {
  useMapEvents({ click: e => onPick(e.latlng.lat, e.latlng.lng) });
  return null;
}

interface Props {
  complaints: Complaint[];
  picked: { lat: number; lng: number } | null;
  onPick: (lat: number, lng: number) => void;
}

export default function MapView({ complaints, picked, onPick }: Props) {
  return (
    <MapContainer center={[17.385, 78.4867]} zoom={12} className="h-full w-full">
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      <ClickCapture onPick={onPick} />
      {complaints.map(c => (
        <CircleMarker
          key={c.id}
          center={[c.lat, c.lng]}
          radius={c.status === 'RESOLVED' ? 6 : 9}
          pathOptions={{
            color: PRIORITY_COLOR[c.priority] ?? '#555',
            fillOpacity: c.status === 'RESOLVED' ? 0.25 : 0.8,
          }}
        >
          <Popup>
            <strong>{c.title}</strong>
            <br />
            {c.category.toLowerCase()} · {c.status.toLowerCase().replace('_', ' ')}
          </Popup>
        </CircleMarker>
      ))}
      {picked && <CircleMarker center={[picked.lat, picked.lng]} radius={11} pathOptions={{ color: '#1d4ed8', fillOpacity: 0.15, dashArray: '4' }} />}
    </MapContainer>
  );
}
