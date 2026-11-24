import { authJson } from "@/lib/api";
import type { Account, AccountEvent, AccountPage, AccountStatus, BlockReason, Session } from "@/types/account";
import type { UserProfile, UserRole } from "@/types/identity";

// Conta própria e administração de contas (identity-v1.yaml, #37).

// ---- Minha conta
export const updateMyName = (name: string) => authJson<UserProfile>("PATCH", "/api/v1/users/me", { name });
export const listMySessions = () => authJson<Session[]>("GET", "/api/v1/users/me/sessions");
export const revokeMySession = (id: string) =>
  authJson<void>("DELETE", `/api/v1/users/me/sessions/${encodeURIComponent(id)}`);

// ---- Administração (ADMIN; promover/rebaixar só SUPER_ADMIN)
const user = (id: string) => `/api/v1/admin/users/${encodeURIComponent(id)}`;

export function searchAccounts(opts: { q?: string; status?: AccountStatus | ""; role?: UserRole | ""; page?: number }) {
  const params = new URLSearchParams({ page: String(opts.page ?? 0), size: "20" });
  if (opts.q?.trim()) params.set("q", opts.q.trim());
  if (opts.status) params.set("status", opts.status);
  if (opts.role) params.set("role", opts.role);
  return authJson<AccountPage>("GET", `/api/v1/admin/users?${params}`);
}
export const getAccount = (id: string) => authJson<Account>("GET", user(id));
export const getAccountEvents = (id: string) => authJson<AccountEvent[]>("GET", `${user(id)}/events?size=50`);
export const grantAdmin = (id: string) => authJson<Account>("PUT", `${user(id)}/admin-role`);
export const revokeAdmin = (id: string) => authJson<Account>("DELETE", `${user(id)}/admin-role`);
export const blockAccount = (id: string, reason: BlockReason, note?: string) =>
  authJson<Account>("POST", `${user(id)}/block`, { reason, ...(note ? { note } : {}) });
export const unblockAccount = (id: string) => authJson<Account>("DELETE", `${user(id)}/block`);

export const statusLabel: Record<AccountStatus, string> = {
  PENDING_VERIFICATION: "E-mail não confirmado",
  ACTIVE: "Ativa",
  BLOCKED: "Bloqueada",
};

export const roleLabel: Record<UserRole, string> = {
  USER: "Motorista",
  STATION_MANAGER: "Gerente de posto",
  ADMIN: "Administrador",
  SUPER_ADMIN: "Super admin",
};

export const blockReasonLabel: Record<BlockReason, string> = {
  ABUSIVE_BEHAVIOR: "Comportamento abusivo",
  SPAM: "Spam",
  FRAUD: "Fraude",
  SECURITY_RISK: "Risco de segurança",
  OTHER: "Outro",
};

export const eventLabel: Record<AccountEvent["action"], string> = {
  ADMIN_GRANTED: "Virou administrador",
  ADMIN_REVOKED: "Deixou de ser administrador",
  BLOCKED: "Conta bloqueada",
  UNBLOCKED: "Conta desbloqueada",
  NAME_CHANGED: "Nome alterado",
  PASSWORD_RESET: "Senha redefinida",
};

export function accountErrorMessage(code?: string, status?: number): string {
  switch (code) {
    case "USER_NOT_FOUND": return "Conta não encontrada.";
    case "ACCOUNT_ACTION_NOT_ALLOWED": return "Você não tem permissão para essa ação nesta conta.";
    case "INVALID_ACCOUNT_STATE": return "Essa ação não vale para o estado atual da conta (ex.: gerente de posto não pode virar admin).";
    case "SESSION_NOT_FOUND": return "Essa sessão já foi encerrada.";
    case "ACCESS_DENIED": return "Esta área é só para administradores.";
  }
  if (status === 0) return "Sem conexão com o servidor.";
  if (status === 400) return "Dados inválidos.";
  return "O servidor falhou. Tente de novo.";
}
