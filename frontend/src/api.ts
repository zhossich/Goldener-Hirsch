import type { Availability, Place, Settings, Slot, Visit } from './types';
import { diningFetch } from './runtime';
const apiBase = (document.querySelector('meta[name="dining-api"]')?.getAttribute('content') || '/api').replace(/\/$/, '');
export class DiningServiceError extends Error {
  constructor(public status: number, message: string) { super(message); }
}
async function request<T>(path: string, body?: unknown, signal?: AbortSignal): Promise<T> {
  const reply = await diningFetch(apiBase + path, { method: body ? 'POST' : 'GET', signal, cache: 'no-store',
    ...(body ? { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) } : {}) });
  const data = await reply.json().catch(() => ({}));
  if (!reply.ok) throw new DiningServiceError(reply.status, data.message || 'The dining room service is unavailable.');
  return data as T;
}
export const dining = {
  settings(signal?: AbortSignal) { return request<Settings>('/settings', undefined, signal); },
  availability(slot: Slot, signal?: AbortSignal) { return request<{ seats: Availability }>('/availability?' + new URLSearchParams(slot), undefined, signal); },
  reserve(details: Place & { name: string; email: string; requestId: string }) { return request<Visit>('/reservations', details); },
  order(details: (Place | { visitCode: string }) & { items: { id: string; quantity: number }[]; instructions: string; requestId: string }) { return request<Visit>('/orders', details); },
  visit(code: string, signal?: AbortSignal) { return request<Visit>('/visits/' + encodeURIComponent(code), undefined, signal); }
};
const key = 'maison-folio.visits.v1';
export function savedVisits(): string[] {
  try { const stored: unknown = JSON.parse(localStorage.getItem(key) || '[]'); return Array.isArray(stored) ? stored.filter((c): c is string => typeof c === 'string').slice(0,12) : []; }
  catch { return []; }
}
export function remember(code: string) {
  try { localStorage.setItem(key, JSON.stringify([code,...savedVisits().filter(c => c !== code)].slice(0,12))); } catch { /* The confirmation still shows the recovery reference. */ }
}
export const errorMessage = (e: unknown) => e instanceof Error && !(e instanceof TypeError) ? e.message : 'Connection interrupted. Please try again.';
