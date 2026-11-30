import { authJson, getJson } from "@/lib/api";
import type { Station, StationPage } from "@/types/station";

export const PAGE_SIZE = 20;

// Busca pública: nome, endereço ou cidade, sem ligar pra acento.
export function searchStations(q: string, page: number, signal?: AbortSignal) {
  const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (q.trim()) params.set("q", q.trim());
  return getJson<StationPage>(`/api/v1/stations?${params}`, signal);
}

// Busca cada palavra separada e junta os resultados. Quem bate com mais palavras vem primeiro.
export async function searchSimilar(words: string[], signal?: AbortSignal) {
  const pages = await Promise.all(words.map((word) => searchStations(word, 0, signal)));
  const hits = new Map<string, { station: Station; score: number }>();
  for (const page of pages) {
    for (const station of page.items) {
      const found = hits.get(station.id);
      if (found) found.score += 1;
      else hits.set(station.id, { station, score: 1 });
    }
  }
  return Array.from(hits.values())
    .sort((a, b) => b.score - a.score || a.station.name.localeCompare(b.station.name, "pt-BR"))
    .map((hit) => hit.station)
    .slice(0, PAGE_SIZE);
}

export function getStation(id: string) {
  return getJson<Station>(`/api/v1/stations/${encodeURIComponent(id)}`);
}

// Postos mais perto de uma posição (exige login). A posição não fica salva no backend.
export function nearbyStations(latitude: number, longitude: number, radiusKm = 15) {
  const params = new URLSearchParams({
    latitude: latitude.toFixed(5),
    longitude: longitude.toFixed(5),
    radiusKm: String(radiusKm),
    limit: "20",
  });
  return authJson<Station[]>("GET", `/api/v1/stations/nearby?${params}`);
}

// Todos os postos ativos, página por página (para o mapa, que mostra todos de uma vez).
export async function listAllStations(signal?: AbortSignal) {
  const all: Station[] = [];
  for (let page = 0; page < 25; page++) {
    const result = await searchStations("", page, signal);
    all.push(...result.items);
    if (result.items.length === 0 || all.length >= result.total) break;
  }
  return all;
}
