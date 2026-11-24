"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { AccountStatusBadge } from "@/components/account-status-badge";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { accountErrorMessage, roleLabel, searchAccounts, statusLabel } from "@/lib/account-api";
import { ApiError } from "@/lib/api";
import type { Account, AccountStatus } from "@/types/account";
import type { UserRole } from "@/types/identity";

const selectCls = "h-12 rounded-2xl border border-line bg-surface px-3 text-sm text-ink";

export default function AdminUsuariosPage() {
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [status, setStatus] = useState<AccountStatus | "">("");
  const [role, setRole] = useState<UserRole | "">("");
  const [items, setItems] = useState<Account[] | null>(null);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    document.title = "Administrar usuários · FuelFinder";
    const t = setTimeout(() => setDebounced(query), 300);
    return () => clearTimeout(t);
  }, [query]);

  useEffect(() => {
    let alive = true;
    setError(null);
    searchAccounts({ q: debounced, status, role, page: 0 })
      .then((p) => {
        if (!alive) return;
        setItems(p.items);
        setTotal(p.total);
        setPage(0);
      })
      .catch((e) => alive && setError(e instanceof ApiError ? accountErrorMessage(e.code, e.status) : "Erro inesperado."));
    return () => {
      alive = false;
    };
  }, [debounced, status, role]);

  async function more() {
    const p = await searchAccounts({ q: debounced, status, role, page: page + 1 });
    setItems((list) => [...(list ?? []), ...p.items]);
    setPage(page + 1);
  }

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight text-ink">Administrar usuários</h1>
        <p className="mt-1 text-muted">Busque contas, bloqueie quem abusar e gerencie administradores.</p>
      </div>

      <div className="flex flex-col gap-3 sm:flex-row">
        <input
          type="search"
          aria-label="Buscar por nome ou e-mail"
          placeholder="Buscar por nome ou e-mail"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          className="h-12 flex-1 rounded-2xl border border-line bg-surface px-4 text-base text-ink outline-none placeholder:text-muted/70 focus:border-brand focus:ring-4 focus:ring-brand/15"
        />
        <select aria-label="Situação" className={selectCls} value={status} onChange={(e) => setStatus(e.target.value as AccountStatus | "")}>
          <option value="">Todas as situações</option>
          {(Object.keys(statusLabel) as AccountStatus[]).map((s) => <option key={s} value={s}>{statusLabel[s]}</option>)}
        </select>
        <select aria-label="Papel" className={selectCls} value={role} onChange={(e) => setRole(e.target.value as UserRole | "")}>
          <option value="">Todos os papéis</option>
          {(Object.keys(roleLabel) as UserRole[]).map((r) => <option key={r} value={r}>{roleLabel[r]}</option>)}
        </select>
      </div>

      {error ? <Alert tone="error" title={error} /> : null}
      {items === null && !error ? (
        <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
      ) : null}
      {items && items.length === 0 ? <p className="rounded-2xl bg-sunk p-6 text-center text-muted">Nenhuma conta encontrada.</p> : null}

      {items && items.length > 0 ? (
        <>
          <p className="text-sm text-muted">{total} conta(s)</p>
          <ul className="flex flex-col gap-3">
            {items.map((a) => (
              <li key={a.id}>
                <Link
                  href={`/admin/usuarios/${a.id}`}
                  className="flex items-center justify-between gap-4 rounded-2xl bg-surface p-4 ring-1 ring-line transition-colors hover:ring-brand"
                >
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-ink">{a.name}</p>
                    <p className="truncate text-sm text-muted">{a.email} · {a.roles.map((r) => roleLabel[r]).join(", ")}</p>
                  </div>
                  <AccountStatusBadge status={a.status} />
                </Link>
              </li>
            ))}
          </ul>
          {items.length < total ? (
            <button type="button" onClick={more} className="rounded-full py-3 text-sm font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft">
              Ver mais
            </button>
          ) : null}
        </>
      ) : null}
    </div>
  );
}
