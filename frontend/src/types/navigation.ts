// Tipos espelhados do contrato docs/openapi/navigation-v1.yaml.

import type { OperatingStatus } from "@/types/station";

export type Maneuver =
  | "CONTINUE"
  | "TURN_SLIGHT_LEFT"
  | "TURN_LEFT"
  | "TURN_SHARP_LEFT"
  | "TURN_SLIGHT_RIGHT"
  | "TURN_RIGHT"
  | "TURN_SHARP_RIGHT"
  | "KEEP_LEFT"
  | "KEEP_RIGHT"
  | "U_TURN"
  | "U_TURN_LEFT"
  | "U_TURN_RIGHT"
  | "ENTER_ROUNDABOUT"
  | "LEAVE_ROUNDABOUT"
  | "FERRY"
  | "VIA_REACHED"
  | "ARRIVE"
  | "UNKNOWN";

export interface Instruction {
  text: string;
  streetName: string;
  maneuver: Maneuver;
  distanceMeters: number;
  durationSeconds: number;
  pointRange: [number, number];
  exitNumber: number | null;
}

export interface RouteResponse {
  station: {
    id: string;
    name: string;
    address: { street: string; city: string; state: string };
    location: { latitude: number; longitude: number };
    operatingStatus: OperatingStatus;
  };
  distanceMeters: number;
  durationSeconds: number;
  bbox: [number, number, number, number];
  // GeoJSON: [longitude, latitude]
  geometry: { type: "LineString"; coordinates: [number, number][] };
  instructions: Instruction[];
  externalLinks: ExternalLinks;
  attribution: { copyrights: string[]; url: string };
}

export interface LatLng {
  latitude: number;
  longitude: number;
}

// ExternalNavigationLinks do backend (também vem no erro ROUTE_CALCULATION como fallback).
export interface ExternalLinks {
  googleMaps: string;
  waze: string;
}
