"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError } from "@/lib/api";
import { getMe } from "@/lib/identity-api";
import type { UserProfile, UserRole } from "@/types/identity";

type State =
  | { kind: "loading" }
  | { kind: "ok"; user: UserProfile }
  | { kind: "denied" }
  | { kind: "error" };

// Confere se quem está logado tem um dos papéis. Sem sessão, manda pro login e volta depois.
// É só conforto de tela: quem garante a permissão de verdade é o backend.
export function useRequireRole(roles: UserRole[]): State {
  const router = useRouter();
  const pathname = usePathname();
  const [state, setState] = useState<State>({ kind: "loading" });
  const key = roles.join(",");

  useEffect(() => {
    let alive = true;
    getMe()
      .then((user) => {
        if (!alive) return;
        const allowed = key.split(",");
        setState(user.roles.some((r) => allowed.includes(r)) ? { kind: "ok", user } : { kind: "denied" });
      })
      .catch((err) => {
        if (!alive) return;
        if (err instanceof ApiError && err.status === 401) {
          router.replace(`/login?next=${encodeURIComponent(pathname)}`);
          return;
        }
        setState({ kind: "error" });
      });
    return () => {
      alive = false;
    };
  }, [key, pathname, router]);

  return state;
}
