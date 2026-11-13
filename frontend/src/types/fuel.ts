// Tipos espelhados do contrato docs/openapi/fuel-v1.yaml.

export type FuelType = "REGULAR_GASOLINE" | "PREMIUM_GASOLINE" | "DIESEL" | "DIESEL_S10" | "ETHANOL";

export const FUEL_TYPES: FuelType[] = ["REGULAR_GASOLINE", "PREMIUM_GASOLINE", "ETHANOL", "DIESEL", "DIESEL_S10"];

export type OperationalReason =
  | "MAINTENANCE"
  | "TEMPORARY_SHORTAGE"
  | "TEMPORARY_CLOSURE"
  | "PENDING_OPERATIONAL_UPDATE"
  | "OTHER";

export interface PriceHistory {
  stationId: string;
  fuel: FuelType;
  days: number;
  points: { price: number; previousPrice: number | null; changedAt: string }[];
}

export interface PriceUpdate {
  fuel: Fuel;
  plausibility: {
    reference: number;
    referenceSource: "STATION_HISTORY" | "CITY_AVERAGE";
    deviationPercent: number;
    outlierConfirmed: boolean;
  } | null;
}

export interface FuelAuditEvent {
  fuel: FuelType;
  action: "OUTLIER_FLAGGED" | "OUTLIER_CONFIRMED" | "MARKED_UNAVAILABLE" | "REACTIVATED";
  actorId: string;
  details: string | null;
  occurredAt: string;
}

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
