import type { Metadata } from "next";
import { AuthShell } from "@/components/auth-shell";
import { LoginForm } from "./login-form";

export const metadata: Metadata = { title: "Entrar · FuelFinder" };

export default function LoginPage() {
  return (
    <AuthShell title="Entrar" subtitle="Que bom te ver de novo.">
      <LoginForm />
    </AuthShell>
  );
}
