import { statusLabel } from "@/lib/account-api";
import type { AccountStatus } from "@/types/account";

// Situação da conta: ativa (verde), bloqueada (vermelho) ou e-mail não confirmado (neutro).
export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  const cls =
    status === "BLOCKED" ? "bg-danger/10 text-danger" : status === "ACTIVE" ? "bg-brand-soft text-brand-strong" : "bg-sunk text-muted";
  return <span className={`shrink-0 rounded-full px-3 py-1 text-xs font-semibold ${cls}`}>{statusLabel[status]}</span>;
}
