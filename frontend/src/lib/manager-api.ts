import { authJson } from "@/lib/api";
import type { FuelAuditEvent, FuelType, OperationalReason, PriceUpdate, StationFuels, Fuel } from "@/types/fuel";
import type { Station, StationAuditEvent } from "@/types/station";

// Rotas do gerente (station-v1.yaml e fuel-v1.yaml). O posto vem do vínculo, nunca da URL.

const base = "/api/v1/manager/station";

export const getMyStation = () => authJson<Station>("GET", base);
export const closeMyStation = (reason: string) => authJson<Station>("POST", `${base}/temporary-closure`, { reason });
export const reopenMyStation = () => authJson<Station>("DELETE", `${base}/temporary-closure`);

export const getMyFuels = () => authJson<StationFuels>("GET", `${base}/fuels`);
export const publishPrice = (fuel: FuelType, price: number, confirmOutlier = false, justification?: OperationalReason, justificationNote?: string) =>
  authJson<PriceUpdate>("PUT", `${base}/fuels/${fuel}/price`, {
    price,
    ...(confirmOutlier ? { confirmOutlier: true } : {}),
    ...(justification ? { justification } : {}),
    ...(justificationNote ? { justificationNote } : {}),
  });
export const markUnavailable = (fuel: FuelType, reason: OperationalReason, note?: string) =>
  authJson<Fuel>("POST", `${base}/fuels/${fuel}/unavailability`, { reason, ...(note ? { note } : {}) });
export const markAvailable = (fuel: FuelType) => authJson<Fuel>("DELETE", `${base}/fuels/${fuel}/unavailability`);
export const getFuelAudit = () => authJson<FuelAuditEvent[]>("GET", `${base}/fuels/audit?size=20`);
export const getStationAudit = () => authJson<StationAuditEvent[]>("GET", `${base}/audit?size=20`);

export const operationalLabel: Record<OperationalReason, string> = {
  MAINTENANCE: "Manutenção",
  TEMPORARY_SHORTAGE: "Falta temporária",
  TEMPORARY_CLOSURE: "Fechamento temporário",
  PENDING_OPERATIONAL_UPDATE: "Atualização operacional pendente",
  OTHER: "Outro",
};

export function managerErrorMessage(code?: string, status?: number) {
  switch (code) {
    case "NOT_A_STATION_MANAGER": return "Sua conta não está vinculada a um posto. Peça ao administrador e entre de novo.";
    case "ACCESS_DENIED": return "Esta área é só para gerentes de posto.";
    case "FUEL_NOT_OFFERED": return "Esse combustível ainda não tem preço publicado.";
    case "INVALID_FUEL_STATE": return "O combustível já está nesse estado.";
    case "INVALID_STATION_STATE": return "Essa ação não vale para o estado atual do posto.";
    case "PRICE_MODIFIED": return "O preço mudou enquanto você editava. Confira e publique de novo.";
    case "FUEL_UNAVAILABLE": return "Esse combustível está marcado em falta.";
  }
  if (status === 0) return "Sem conexão com o servidor.";
  if (status === 400) return "Dados inválidos. Confira o valor (até R$ 99,99).";
  return "O servidor falhou. Tente de novo.";
}
