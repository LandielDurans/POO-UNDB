// Tipos espelhados do contrato docs/openapi/fuel-v1.yaml.

export type FuelType = "REGULAR_GASOLINE" | "PREMIUM_GASOLINE" | "DIESEL" | "DIESEL_S10" | "ETHANOL";

export interface Fuel {
  fuel: FuelType;
  price: number;
  priceUpdatedAt: string;
  stale: boolean; // 15 dias ou mais sem atualizar
  available: boolean;
  unavailability: { reason: string; note: string | null; since: string } | null;
}

export interface StationFuels {
  stationId: string;
  fuels: Fuel[];
}

export interface FuelEstimate {
  stationId: string;
  fuel: FuelType;
  amount: number;
  price: number;
  liters: number;
  stalePrice: boolean;
  warning: string | null;
}
