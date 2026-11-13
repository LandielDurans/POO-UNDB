"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { FavoriteButton } from "@/components/favorite-button";
import { FuelPrices } from "@/components/fuel-prices";
import { PriceHistory } from "@/components/price-history";
import { StationReviews } from "@/components/station-reviews";
import { StationCover } from "@/components/station-cover";
import { StationStatus } from "@/components/station-status";
import { primaryButton } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { getStation } from "@/lib/station-api";
import { formatHours } from "@/lib/station-format";
import { useAutoRefresh } from "@/lib/use-auto-refresh";
import type { Station } from "@/types/station";

type State = { kind: "loading" } | { kind: "found"; station: Station } | { kind: "not-found" } | { kind: "error" };

export function StationDetails({ id }: { id: string }) {
  const [state, setState] = useState<State>({ kind: "loading" });

  const load = useCallback(
    (silent: boolean) => {
      getStation(id)
        .then((station) => setState({ kind: "found", station }))
        .catch((error) => {
          // na atualização automática, um erro passageiro não apaga o que já está na tela
          if (silent) return;
          // 404 = posto não existe ou foi inativado
          const notFound = error instanceof ApiError && (error.status === 404 || error.status === 400);
          setState({ kind: notFound ? "not-found" : "error" });
        });
    },
    [id],
  );

  useEffect(() => load(false), [load]);
  const [refreshKey, setRefreshKey] = useState(0);
  useAutoRefresh(() => {
    load(true);
    setRefreshKey((k) => k + 1);
  });

  if (state.kind === "loading") {
    return (
      <div role="status" className="flex items-center gap-3 text-muted">
        <Spinner className="h-5 w-5" />
        Carregando posto...
      </div>
    );
  }

  if (state.kind !== "found") {
    return (
      <div className="rounded-2xl bg-sunk p-6 text-center">
        <p className="font-semibold text-ink">
          {state.kind === "not-found" ? "Esse posto não foi encontrado" : "Não deu pra carregar o posto"}
        </p>
        <p className="mt-1 text-sm text-muted">
          {state.kind === "not-found"
            ? "Ele pode ter saído do ar ou o link está errado."
            : "Confere se o backend tá rodando e tenta de novo."}
        </p>
        <Link href="/postos" className="mt-4 inline-block font-semibold text-brand-strong underline">
          Voltar pra busca
        </Link>
      </div>
    );
  }

  const { station } = state;
  const { latitude, longitude } = station.location;
  const destination = `${latitude},${longitude}`;

  return (
    <article>
      <Link href="/postos" className="text-sm font-semibold text-brand-strong hover:underline">
        ← Voltar pra busca
      </Link>

      <StationCover
        seed={station.brand ?? station.name}
        className="mt-4 aspect-[16/7] w-full overflow-hidden rounded-2xl ring-1 ring-line"
      />

      <div className="mt-5 flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-ink">{station.name}</h1>
          {station.brand ? <p className="mt-1 font-medium text-brand-strong">{station.brand}</p> : null}
        </div>
        <div className="flex items-center gap-2">
          <StationStatus status={station.operatingStatus} />
          <FavoriteButton stationId={station.id} />
        </div>
      </div>

      {station.temporaryClosure ? (
        <p className="mt-4 rounded-2xl bg-danger/10 p-4 text-sm text-ink">
          <strong>Fechado temporariamente:</strong> {station.temporaryClosure.reason}
        </p>
      ) : null}

      <FuelPrices stationId={station.id} refreshKey={refreshKey} />
      <PriceHistory stationId={station.id} />

      <h2 className="mt-8 text-xl font-bold text-ink">Sobre o posto</h2>
      <dl className="mt-3 divide-y divide-line rounded-2xl bg-surface ring-1 ring-line">
        <div className="px-5 py-4">
          <dt className="text-sm text-muted">Endereço</dt>
          <dd className="font-semibold text-ink">
            {station.address.street}, {station.address.city} - {station.address.state}
          </dd>
        </div>
        <div className="px-5 py-4">
          <dt className="text-sm text-muted">Horário</dt>
          <dd className="font-semibold text-ink">{formatHours(station.openingHours)}</dd>
        </div>
        <div className="px-5 py-4">
          <dt className="text-sm text-muted">CNPJ</dt>
          <dd className="font-semibold tabular-nums text-ink">{station.cnpj}</dd>
        </div>
      </dl>

      {/* Rota dentro do app (precisa de login). Waze e Maps ficam como alternativa. */}
      <Link href={`/postos/${station.id}/rota`} className={`${primaryButton} mt-6 w-full`}>
        Ir até lá
      </Link>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <a
          href={`https://waze.com/ul?ll=${encodeURIComponent(destination)}&navigate=yes`}
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex h-12 items-center justify-center rounded-full px-4 text-sm font-semibold text-brand-strong ring-1 ring-line transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
        >
          Abrir no Waze
        </a>
        <a
          href={`https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(destination)}&travelmode=driving`}
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex h-12 items-center justify-center rounded-full px-4 text-sm font-semibold text-brand-strong ring-1 ring-line transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
        >
          Google Maps
        </a>
      </div>

      <StationReviews stationId={station.id} />
    </article>
  );
}
