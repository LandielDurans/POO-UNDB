import { authJson } from "@/lib/api";
import type {
  InactivationReason,
  ManagerEndReason,
  Station,
  StationManager,
  StationPage,
  StationRequest,
} from "@/types/station";

// Rotas de ADMIN do contrato docs/openapi/station-v1.yaml (exigem papel ADMIN ou SUPER_ADMIN).

const base = "/api/v1/admin/stations";
const byId = (id: string) => `${base}/${encodeURIComponent(id)}`;

export function adminSearchStations(q: string, page: number) {
  const params = new URLSearchParams({ page: String(page), size: "20", includeInactive: "true" });
  if (q.trim()) params.set("q", q.trim());
  return authJson<StationPage>("GET", `${base}?${params}`);
}

export const adminGetStation = (id: string) => authJson<Station>("GET", byId(id));
export const createStation = (data: StationRequest) => authJson<Station>("POST", base, data);
export const updateStation = (id: string, data: StationRequest) => authJson<Station>("PUT", byId(id), data);

export const closeStation = (id: string, reason: string) =>
  authJson<Station>("POST", `${byId(id)}/temporary-closure`, { reason });
export const reopenStation = (id: string) => authJson<Station>("DELETE", `${byId(id)}/temporary-closure`);

export const inactivateStation = (id: string, reason: InactivationReason, note?: string) =>
  authJson<Station>("POST", `${byId(id)}/inactivation`, { reason, ...(note ? { note } : {}) });

export const getManager = (id: string) => authJson<StationManager>("GET", `${byId(id)}/manager`);
export const assignManager = (id: string, email: string, reason?: ManagerEndReason, note?: string) =>
  authJson<StationManager>("PUT", `${byId(id)}/manager`, {
    email,
    ...(reason ? { reason } : {}),
    ...(note ? { note } : {}),
  });
export const removeManager = (id: string, reason: Exclude<ManagerEndReason, "REPLACED">, note?: string) =>
  authJson<void>("POST", `${byId(id)}/manager/removal`, { reason, ...(note ? { note } : {}) });

export const inactivationLabel: Record<InactivationReason, string> = {
  PERMANENTLY_CLOSED: "Encerrado permanentemente",
  DUPLICATE_REGISTRATION: "Cadastro duplicado",
  INVALID_INFORMATION: "Informações inválidas",
  INTERDICTED: "Interditado",
  OTHER: "Outro",
};

export const managerEndLabel: Record<ManagerEndReason, string> = {
  DISMISSED: "Desligamento",
  FIRED: "Demissão",
  ROLE_CHANGE: "Mudança de função",
  REPLACED: "Substituição do responsável",
  OTHER: "Outro",
};

// Mensagens dos códigos de erro do módulo de postos.
export function stationErrorMessage(code?: string, status?: number): string {
  switch (code) {
    case "CNPJ_ALREADY_REGISTERED": return "Já existe um posto ativo com esse CNPJ.";
    case "INVALID_STATION_STATE": return "Essa ação não vale para o estado atual do posto.";
    case "STATION_MODIFIED": return "O posto foi alterado por outra pessoa. Recarregue a página.";
    case "STATION_NOT_FOUND": return "Posto não encontrado.";
    case "USER_NOT_FOUND": return "Não existe conta com esse e-mail.";
    case "INVALID_MANAGER_ACCOUNT": return "Essa conta não pode ser gerente (inativa ou administradora).";
    case "USER_ALREADY_MANAGES_STATION": return "Essa conta já gerencia outro posto.";
    case "STATION_MANAGER_NOT_FOUND": return "Esse posto não tem gerente.";
    case "ACCESS_DENIED": return "Sua conta não tem permissão de administrador.";
  }
  if (status === 0) return "Sem conexão com o servidor.";
  if (status === 400) return "Algum dado está inválido. Confira os campos (CNPJ, coordenadas, horário).";
  return "O servidor falhou. Tente de novo.";
}
