"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { SiteHeader } from "@/components/site-header";
import { StationStatus } from "@/components/station-status";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { listFavorites, removeFavorite } from "@/lib/review-api";
import type { Favorite } from "@/types/review";

export default function FavoritosPage() {
  const router = useRouter();
  const [items, setItems] = useState<Favorite[] | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    document.title = "Favoritos · FuelFinder";
    listFavorites()
      .then(setItems)
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) router.replace("/login?next=/favoritos");
        else setError(true);
      });
  }, [router]);

  async function remove(id: string) {
    await removeFavorite(id).catch(() => {});
    setItems((list) => list?.filter((f) => f.stationId !== id) ?? null);
  }

  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <h1 className="text-3xl font-bold tracking-tight text-ink">Meus favoritos</h1>
        <p className="mt-2 text-muted">Os postos que você salvou, do mais recente ao mais antigo.</p>
        <div className="mt-6">
          {error ? <Alert tone="error" title="Não deu pra carregar seus favoritos" /> : null}
          {items === null && !error ? (
            <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
          ) : null}
          {items && items.length === 0 ? (
            <p className="rounded-2xl bg-sunk p-6 text-center text-muted">
              Nenhum favorito ainda. Abra um posto e toque em “Favoritar”.{" "}
              <Link href="/postos" className="font-semibold text-brand-strong underline">Buscar postos</Link>
            </p>
          ) : null}
          <ul className="flex flex-col gap-3">
            {items?.map((f) => (
              <li key={f.stationId} className="flex items-center justify-between gap-4 rounded-2xl bg-surface p-4 ring-1 ring-line">
                <Link href={`/postos/${f.stationId}`} className="min-w-0 flex-1 hover:underline">
                  <p className="truncate font-semibold text-ink">{f.name}</p>
                  <p className="truncate text-sm text-muted">{f.address.street} · {f.address.city}/{f.address.state}</p>
                </Link>
                <StationStatus status={f.operatingStatus} />
                <button type="button" onClick={() => remove(f.stationId)} aria-label={`Remover ${f.name} dos favoritos`} className="text-xl text-danger">♥</button>
              </li>
            ))}
          </ul>
        </div>
      </main>
    </div>
  );
}
