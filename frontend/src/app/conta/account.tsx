"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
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
      <p className="text-2xl font-bold text-ink">Olá, {user.name.split(" ")[0]}!</p>

      <dl className="flex flex-col gap-4 rounded-2xl bg-surface p-5 ring-1 ring-line">
        <div>
          <dt className="text-sm text-muted">Nome</dt>
          <dd className="font-semibold text-ink">{user.name}</dd>
        </div>
        <div>
          <dt className="text-sm text-muted">E-mail</dt>
          <dd className="font-semibold text-ink">{user.email}</dd>
        </div>
        <div>
          <dt className="text-sm text-muted">Tipo de conta</dt>
          <dd className="font-semibold text-ink">
            {user.roles.map((role) => roleLabel[role]).join(", ")}
          </dd>
        </div>
      </dl>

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
