import { getJson } from "@/lib/api";
import type { FuelEstimate, FuelType, PriceHistory, StationFuels } from "@/types/fuel";

export function getPriceHistory(stationId: string, fuel: FuelType, days = 30) {
  return getJson<PriceHistory>(
    `/api/v1/stations/${encodeURIComponent(stationId)}/fuels/${fuel}/history?days=${days}`,
  );
}

// Rotas públicas: qualquer um vê o preço, sem login.

export function getStationFuels(stationId: string, signal?: AbortSignal) {
  return getJson<StationFuels>(`/api/v1/stations/${encodeURIComponent(stationId)}/fuels`, signal);
}

export function estimateLiters(stationId: string, fuel: FuelType, amount: number) {
  const params = new URLSearchParams({ amount: amount.toFixed(2) });
  return getJson<FuelEstimate>(
    `/api/v1/stations/${encodeURIComponent(stationId)}/fuels/${fuel}/estimate?${params}`,
  );
}
