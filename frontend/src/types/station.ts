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
  /** Só nas rotas de admin, para postos inativos. */
  inactivation?: { at: string; reason: InactivationReason; note: string | null } | null;
}

export type InactivationReason =
  | "PERMANENTLY_CLOSED"
  | "DUPLICATE_REGISTRATION"
  | "INVALID_INFORMATION"
  | "INTERDICTED"
  | "OTHER";

export type ManagerEndReason = "DISMISSED" | "FIRED" | "ROLE_CHANGE" | "REPLACED" | "OTHER";

export interface StationManager {
  userId: string;
  name: string;
  email: string;
  since: string;
}

export interface StationRequest {
  name: string;
  cnpj: string;
  brand: string | null;
  street: string;
  city: string;
  state: string;
  latitude: number;
  longitude: number;
  openingHours: OpeningHours;
}

export interface StationPage {
  items: Station[];
  page: number;
  size: number;
  total: number;
}

// AuditEventResponse (GET /api/v1/manager/station/audit).
export type StationAuditAction =
  | "CREATED"
  | "UPDATED"
  | "TEMPORARILY_CLOSED"
  | "REOPENED"
  | "INACTIVATED"
  | "MANAGER_ASSIGNED"
  | "MANAGER_REPLACED"
  | "MANAGER_REMOVED";

export interface StationAuditEvent {
  action: StationAuditAction;
  actorId: string;
  details: string | null;
  occurredAt: string;
}
