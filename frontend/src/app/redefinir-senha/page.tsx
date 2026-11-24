import type { Metadata } from "next";
import { Suspense } from "react";
import { AuthShell } from "@/components/auth-shell";
import { ResetPasswordForm } from "./reset-password-form";

export const metadata: Metadata = { title: "Nova senha · FuelFinder" };

// O link do e-mail chega como /redefinir-senha?token=... (PASSWORD_RESET_LINK_BASE_URL no backend).
// Suspense é exigido pelo Next quando um Client Component lê useSearchParams.
export default function RedefinirSenhaPage() {
  return (
    <AuthShell title="Criar senha nova" subtitle="Escolha uma senha que você não usa em outro lugar.">
      <Suspense fallback={<p className="text-sm text-muted">Carregando...</p>}>
        <ResetPasswordForm />
      </Suspense>
    </AuthShell>
  );
}
