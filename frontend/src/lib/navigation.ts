import { authPostJson } from "@/lib/api";
import type { LatLng, RouteResponse } from "@/types/navigation";

// A posição vai no corpo do POST (nunca na URL), como o backend pede por privacidade.
export function calculateRoute(stationId: string, origin: LatLng) {
  return authPostJson<RouteResponse>("/api/v1/navigation/routes", { stationId, origin });
}

// Distância em metros entre dois pontos (fórmula de haversine).
export function distanceMeters(a: LatLng, b: LatLng) {
  const R = 6_371_000;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(b.latitude - a.latitude);
  const dLon = toRad(b.longitude - a.longitude);
  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(a.latitude)) * Math.cos(toRad(b.latitude)) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

// Ponto do traçado mais perto da pessoa: diz em que trecho ela está e se saiu da rota.
export function nearestPoint(coords: [number, number][], position: LatLng) {
  let index = 0;
  let best = Infinity;
  coords.forEach(([longitude, latitude], i) => {
    const d = distanceMeters(position, { latitude, longitude });
    if (d < best) {
      best = d;
      index = i;
    }
  });
  return { index, distance: best };
}

export function formatDistance(meters: number) {
  if (meters < 1000) return `${Math.round(meters / 10) * 10} m`;
  return `${(meters / 1000).toLocaleString("pt-BR", { maximumFractionDigits: 1 })} km`;
}

export function formatDuration(seconds: number) {
  const minutes = Math.max(1, Math.round(seconds / 60));
  if (minutes < 60) return `${minutes} min`;
  return `${Math.floor(minutes / 60)} h ${minutes % 60} min`;
}

// Centro de São Luís: partida quando o GPS falha ou aponta para fora do Maranhão.
export const SAO_LUIS_CENTER: LatLng = { latitude: -2.5307, longitude: -44.3068 };

// Caixa aproximada do Maranhão. No computador, a localização pelo IP costuma cair fora dela.
export function insideMaranhao({ latitude, longitude }: LatLng) {
  return latitude > -10.3 && latitude < -1 && longitude > -48.8 && longitude < -41.7;
}
