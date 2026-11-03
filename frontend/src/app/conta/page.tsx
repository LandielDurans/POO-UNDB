import type { Metadata } from "next";
import { AuthShell } from "@/components/auth-shell";
import { Account } from "./account";

export const metadata: Metadata = { title: "Minha conta · FuelFinder" };

export default function ContaPage() {
  return (
    <AuthShell title="Minha conta" subtitle="Seus dados no FuelFinder.">
      <Account />
    </AuthShell>
  );
}
