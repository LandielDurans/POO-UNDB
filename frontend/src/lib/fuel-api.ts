import { getJson } from "@/lib/api";
import type { FuelEstimate, FuelType, StationFuels } from "@/types/fuel";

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
