import { getJson } from "@/lib/api";
import type { Station, StationPage } from "@/types/station";

export const PAGE_SIZE = 20;

// Busca pública: nome, endereço ou cidade, sem ligar pra acento.
export function searchStations(q: string, page: number, signal?: AbortSignal) {
  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (q.trim()) params.set("q", q.trim());
  return getJson<StationPage>(`/api/v1/stations?${params}`, signal);
}

export function getStation(id: string) {
  return getJson<Station>(`/api/v1/stations/${encodeURIComponent(id)}`);
}
