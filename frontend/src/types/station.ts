// Tipos espelhados do contrato docs/openapi/station-v1.yaml.

export type OperatingStatus = "OPEN" | "CLOSED" | "TEMPORARILY_CLOSED";

export interface OpeningHours {
  alwaysOpen: boolean;
  opensAt: string | null;
  closesAt: string | null;
}

export interface Station {
  id: string;
  name: string;
  cnpj: string;
  brand: string | null;
  address: { street: string; city: string; state: string };
  location: { latitude: number; longitude: number };
  openingHours: OpeningHours;
  operatingStatus: OperatingStatus;
  temporaryClosure: { since: string; reason: string } | null;
  distanceMeters: number | null;
  status: "ACTIVE" | "INACTIVE";
}

export interface StationPage {
  items: Station[];
  page: number;
  size: number;
  total: number;
}
