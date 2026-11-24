import type { Metadata } from "next";
import { AuthShell } from "@/components/auth-shell";
import { ForgotPasswordForm } from "./forgot-password-form";

export const metadata: Metadata = { title: "Esqueci minha senha · FuelFinder" };

export default function EsqueciSenhaPage() {
  return (
    <AuthShell title="Esqueci minha senha" subtitle="Enviamos um link para você criar uma senha nova.">
      <ForgotPasswordForm />
    </AuthShell>
  );
}
