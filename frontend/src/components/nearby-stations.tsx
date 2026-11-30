"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { CardPrices } from "@/components/card-prices";
import { StationStatus } from "@/components/station-status";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { formatDistance, insideMaranhao, SAO_LUIS_CENTER } from "@/lib/navigation";
import { getSession } from "@/lib/session";
import { nearbyStations } from "@/lib/station-api";
import type { LatLng } from "@/types/navigation";
import type { Station } from "@/types/station";

type State =
  | { kind: "locating" }
  | { kind: "login" }
  | { kind: "error"; message: string }
  | { kind: "done"; items: Station[]; approx: boolean };

// Lista "Perto de mim": pega o GPS, cai no centro de São Luís se ele falhar ou vier de fora do Maranhão.
export function NearbyStations({ refreshKey }: { refreshKey: number }) {
  const [state, setState] = useState<State>({ kind: "locating" });

  useEffect(() => {
    if (!getSession()) return setState({ kind: "login" });
    let alive = true;

    async function load(origin: LatLng, approx: boolean) {
      try {
        const items = await nearbyStations(origin.latitude, origin.longitude);
        if (alive) setState({ kind: "done", items, approx });
      } catch (e) {
        if (!alive) return;
        if (e instanceof ApiError && e.status === 401) return setState({ kind: "login" });
        setState({ kind: "error", message: "Não deu pra buscar os postos perto de você. Tenta de novo." });
      }
    }

    if (!("geolocation" in navigator)) {
      load(SAO_LUIS_CENTER, true);
    } else {
      navigator.geolocation.getCurrentPosition(
        ({ coords }) => {
          const here = { latitude: coords.latitude, longitude: coords.longitude };
          if (insideMaranhao(here)) load(here, false);
          else load(SAO_LUIS_CENTER, true);
        },
        () => load(SAO_LUIS_CENTER, true),
        { enableHighAccuracy: true, timeout: 10_000, maximumAge: 60_000 },
      );
    }
    return () => {
      alive = false;
    };
  }, []);

  if (state.kind === "locating") {
    return (
      <div role="status" className="flex items-center gap-3 text-muted">
        <Spinner className="h-5 w-5" /> Pegando sua localização...
      </div>
    );
  }
  if (state.kind === "login") {
    return (
      <div className="rounded-2xl bg-sunk p-6 text-center">
        <p className="font-semibold text-ink">Entre na sua conta para ver os postos perto de você</p>
        <Link href="/login?next=/postos" className="mt-3 inline-block font-semibold text-brand-strong underline">
          Entrar
        </Link>
      </div>
    );
  }
  if (state.kind === "error") return <Alert tone="error" title={state.message} />;

  return (
    <>
      <p className="mb-3 text-sm text-muted">
        {state.approx
          ? "Não peguei sua localização, então usei o centro de São Luís. "
          : ""}
        {state.items.length === 0
          ? "Nenhum posto num raio de 15 km."
          : `${state.items.length} posto(s) até 15 km, do mais perto pro mais longe.`}
      </p>
      <ul className="flex flex-col gap-3">
        {state.items.map((s) => (
          <li key={s.id}>
            <Link
              href={`/postos/${s.id}`}
              className="block rounded-2xl bg-surface p-4 ring-1 ring-line transition-shadow hover:ring-brand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <p className="font-bold text-ink">{s.name}</p>
                  <p className="truncate text-sm text-muted">
                    {s.address.street}, {s.address.city}
                  </p>
                </div>
                <div className="flex shrink-0 flex-col items-end gap-1">
                  {s.distanceMeters != null ? (
                    <span className="text-sm font-bold text-brand-strong">{formatDistance(s.distanceMeters)}</span>
                  ) : null}
                  <StationStatus status={s.operatingStatus} />
                </div>
              </div>
              <CardPrices stationId={s.id} refreshKey={refreshKey} />
            </Link>
          </li>
        ))}
      </ul>
    </>
  );
}
