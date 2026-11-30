"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { EditName, MySessions } from "@/components/account-sections";
import { Alert } from "@/components/ui/alert";
import { Button, primaryButton } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { getMe, logout, logoutAll } from "@/lib/identity-api";
import type { UserProfile, UserRole } from "@/types/identity";

const roleLabel: Record<UserRole, string> = {
  USER: "Motorista",
  STATION_MANAGER: "Gerente de posto",
  ADMIN: "Administrador",
  SUPER_ADMIN: "Super admin",
};

export function Account() {
  const router = useRouter();
  const [user, setUser] = useState<UserProfile | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [leaving, setLeaving] = useState(false);

  useEffect(() => {
    getMe()
      .then(setUser)
      .catch((err) => {
        // sem sessão ou sessão vencida: manda pro login
        if (err instanceof ApiError && err.status === 401) {
          router.replace("/login");
          return;
        }
        setError("Não deu pra carregar seus dados. Tenta de novo daqui a pouco.");
      });
  }, [router]);

  async function handleLogout(all: boolean) {
    setLeaving(true);
    try {
      await (all ? logoutAll() : logout());
    } finally {
      router.push("/login");
    }
  }

  if (error) return <Alert tone="error" title="Ops">{error}</Alert>;

  if (!user) {
    return (
      <div role="status" className="flex items-center gap-3 text-muted">
        <Spinner className="h-5 w-5" />
        Carregando...
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex items-center gap-4">
        <span
          aria-hidden="true"
          className="grid h-16 w-16 shrink-0 place-items-center rounded-full bg-brand text-2xl font-bold text-on-brand"
        >
          {user.name.trim().charAt(0).toUpperCase()}
        </span>
        <div className="min-w-0">
          <p className="text-2xl font-bold text-ink">Olá, {user.name.split(" ")[0]}!</p>
          <span className="mt-1 inline-block rounded-full bg-brand-soft px-3 py-1 text-xs font-semibold text-brand-strong">
            {user.roles.map((role) => roleLabel[role]).join(", ")}
          </span>
        </div>
      </div>

      <dl className="divide-y divide-line rounded-2xl bg-surface ring-1 ring-line sm:bg-sunk">
        <div className="px-5 py-4">
          <dt className="text-sm text-muted">Nome</dt>
          <dd className="flex flex-wrap items-center justify-between gap-2 font-semibold text-ink">
            {user.name}
            <EditName user={user} onSaved={setUser} />
          </dd>
        </div>
        <div className="px-5 py-4">
          <dt className="text-sm text-muted">E-mail</dt>
          <dd className="break-all font-semibold text-ink">{user.email}</dd>
        </div>
      </dl>

      <nav className="grid gap-3 sm:grid-cols-2">
        {user.roles.some((r) => r === "ADMIN" || r === "SUPER_ADMIN") ? (
          <>
            <Link href="/admin/postos" className={`${primaryButton} bg-ink hover:bg-ink/90`}>
              Administrar postos
            </Link>
            <Link href="/admin/usuarios" className={`${primaryButton} bg-ink hover:bg-ink/90`}>
              Administrar usuários
            </Link>
          </>
        ) : null}
        {user.roles.includes("STATION_MANAGER") ? (
          <Link href="/gerente" className={`${primaryButton} bg-ink hover:bg-ink/90 sm:col-span-2`}>
            Meu posto (preços)
          </Link>
        ) : null}
        <Link href="/favoritos" className="inline-flex h-12 items-center justify-center rounded-full font-semibold text-ink ring-1 ring-line hover:bg-sunk">
          ♥ Favoritos
        </Link>
        <Link href="/ranking" className="inline-flex h-12 items-center justify-center rounded-full font-semibold text-ink ring-1 ring-line hover:bg-sunk">
          Ranking de postos
        </Link>
      </nav>

      <MySessions />

      <div className="flex flex-col gap-3">
        <Button type="button" onClick={() => handleLogout(false)} loading={leaving}>
          Sair
        </Button>
        <button
          type="button"
          onClick={() => handleLogout(true)}
          disabled={leaving}
          className="h-12 rounded-full text-sm font-semibold text-brand-strong transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand disabled:opacity-60"
        >
          Sair de todos os aparelhos
        </button>
      </div>
    </div>
  );
}
