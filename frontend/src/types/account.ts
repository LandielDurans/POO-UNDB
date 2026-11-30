// Tipos espelhados do contrato docs/openapi/identity-v1.yaml (conta própria e administração de contas).
import type { UserRole } from "@/types/identity";

export interface Session {
  id: string;
  createdAt: string;
  lastRefreshedAt: string;
  expiresAt: string;
  current: boolean;
}

export type AccountStatus = "PENDING_VERIFICATION" | "ACTIVE" | "BLOCKED";

export interface Account {
  id: string;
  name: string;
  email: string;
  roles: UserRole[];
  status: AccountStatus;
  createdAt: string;
}

export interface AccountPage {
  items: Account[];
  page: number;
  size: number;
  total: number;
}

export type BlockReason = "ABUSIVE_BEHAVIOR" | "SPAM" | "FRAUD" | "SECURITY_RISK" | "OTHER";

export interface AccountEvent {
  id: string;
  actorId: string;
  action: "ADMIN_GRANTED" | "ADMIN_REVOKED" | "BLOCKED" | "UNBLOCKED" | "NAME_CHANGED" | "PASSWORD_RESET";
  reason: BlockReason | null;
  note: string | null;
  previousValue: string | null;
  newValue: string | null;
  occurredAt: string;
}
