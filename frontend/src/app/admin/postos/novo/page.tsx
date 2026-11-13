"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { StationForm } from "@/components/station-form";
import { ApiError } from "@/lib/api";
import { createStation, stationErrorMessage } from "@/lib/admin-station-api";

export default function NovoPostoPage() {
  const router = useRouter();

  return (
    <div className="flex flex-col gap-6">
      <div>
        <Link href="/admin/postos" className="text-sm font-semibold text-brand-strong hover:underline">← Postos</Link>
        <h1 className="mt-2 text-3xl font-bold tracking-tight text-ink">Novo posto</h1>
      </div>
      <StationForm
        submitLabel="Cadastrar posto"
        onSubmit={async (data) => {
          try {
            const station = await createStation(data);
            router.push(`/admin/postos/${station.id}`);
            return null;
          } catch (err) {
            return err instanceof ApiError ? stationErrorMessage(err.code, err.status) : "Erro inesperado.";
          }
        }}
      />
    </div>
  );
}
