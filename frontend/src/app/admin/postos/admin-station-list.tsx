"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { primaryButton } from "@/components/ui/button";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { adminSearchStations } from "@/lib/admin-station-api";
import type { Station } from "@/types/station";

export function AdminStationList() {
  const [query, setQuery] = useState("");
  const [debounced, setDebounced] = useState("");
  const [stations, setStations] = useState<Station[] | null>(null);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => setDebounced(query), 300);
    return () => clearTimeout(t);
  }, [query]);

  useEffect(() => {
    let alive = true;
    setError(false);
    adminSearchStations(debounced, 0)
      .then((page) => {
        if (!alive) return;
        setStations(page.items);
        setTotal(page.total);
      })
      .catch(() => alive && setError(true));
    return () => {
      alive = false;
    };
  }, [debounced]);

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-ink">Administrar postos</h1>
          <p className="mt-1 text-muted">Cadastre, edite, feche ou inative postos e vincule gerentes.</p>
        </div>
        <Link href="/admin/postos/novo" className={primaryButton}>+ Novo posto</Link>
      </div>

      <input
        type="search"
        aria-label="Buscar postos"
        placeholder="Buscar por nome, endereço ou cidade"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        className="h-12 rounded-2xl border border-line bg-surface px-4 text-base text-ink outline-none placeholder:text-muted/70 focus:border-brand focus:ring-4 focus:ring-brand/15"
      />

      {error ? <Alert tone="error" title="Não deu pra carregar os postos">Tente de novo.</Alert> : null}

      {stations === null && !error ? (
        <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
      ) : null}

      {stations && stations.length === 0 ? (
        <p className="rounded-2xl bg-sunk p-6 text-center text-muted">
          {debounced ? "Nenhum posto encontrado." : "Nenhum posto cadastrado ainda. Comece pelo botão “Novo posto”."}
        </p>
      ) : null}

      {stations && stations.length > 0 ? (
        <>
          <p className="text-sm text-muted">{total} posto(s)</p>
          <ul className="flex flex-col gap-3">
            {stations.map((s) => (
              <li key={s.id}>
                <Link
                  href={`/admin/postos/${s.id}`}
                  className="flex items-center justify-between gap-4 rounded-2xl bg-surface p-4 ring-1 ring-line transition-colors hover:ring-brand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
                >
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-ink">{s.name}</p>
                    <p className="truncate text-sm text-muted">{s.address.street} · {s.address.city}/{s.address.state}</p>
                  </div>
                  <StatusBadge station={s} />
                </Link>
              </li>
            ))}
          </ul>
        </>
      ) : null}
    </div>
  );
}

export function StatusBadge({ station }: { station: Station }) {
  const [label, cls] =
    station.status === "INACTIVE"
      ? ["Inativo", "bg-danger/10 text-danger"]
      : station.operatingStatus === "TEMPORARILY_CLOSED"
        ? ["Fechado temporariamente", "bg-lane/30 text-ink"]
        : station.operatingStatus === "OPEN"
          ? ["Aberto", "bg-brand-soft text-brand-strong"]
          : ["Fechado agora", "bg-sunk text-muted"];
  return <span className={`shrink-0 rounded-full px-3 py-1 text-xs font-semibold ${cls}`}>{label}</span>;
}
