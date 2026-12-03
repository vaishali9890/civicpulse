export type Role = 'CITIZEN' | 'WORKER' | 'ADMIN';

export interface User {
  token: string;
  name: string;
  email: string;
  role: Role;
}

export interface Complaint {
  id: number;
  title: string;
  description: string;
  category: string;
  priority: string;
  status: string;
  lat: number;
  lng: number;
  aiCategory?: string | null;
  aiPriority?: string | null;
  aiConfidence?: number | null;
  duplicateOf?: number | null;
  photoPath?: string | null;
  createdAt: string;
}

export interface Stats {
  total: number;
  byStatus: Record<string, number>;
  byCategory: Record<string, number>;
}
