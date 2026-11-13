import type { Metadata } from "next";
import { AuthShell } from "@/components/auth-shell";
import { LoginForm } from "./login-form";

export const metadata: Metadata = { title: "Entrar · FuelFinder" };

export default function LoginPage() {
  return (
    <AuthShell title="Entre na sua conta" subtitle="Digite seu e-mail e senha para entrar">
      <LoginForm />
    </AuthShell>
  );
}
