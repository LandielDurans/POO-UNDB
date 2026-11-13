"use client";

import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { useRequireRole } from "@/lib/use-require-role";

// Só mostra o conteúdo para ADMIN / SUPER_ADMIN.
export function AdminGate({ children }: { children: React.ReactNode }) {
  const state = useRequireRole(["ADMIN", "SUPER_ADMIN"]);

  if (state.kind === "loading") {
    return (
      <div role="status" className="flex items-center gap-3 text-muted">
        <Spinner className="h-5 w-5" /> Carregando...
      </div>
    );
  }
  if (state.kind === "denied") {
    return <Alert tone="error" title="Acesso restrito">Esta área é só para administradores.</Alert>;
  }
  if (state.kind === "error") {
    return <Alert tone="error" title="Ops">Não deu pra conferir sua conta. Tente de novo.</Alert>;
  }
  return <>{children}</>;
}
