"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { List, LocateFixed, Maximize2, Navigation, X } from "lucide-react";
import { LogoMark } from "@/components/logo-mark";
import { StationStatus } from "@/components/station-status";
import { Spinner } from "@/components/ui/spinner";
import { getStationFuels } from "@/lib/fuel-api";
import { formatPrice, fuelLabel } from "@/lib/fuel-format";
import { distanceMeters, formatDistance, insideMaranhao } from "@/lib/navigation";
import { listAllStations } from "@/lib/station-api";
import type { MapPoint } from "@/components/stations-map";
import type { Fuel, FuelType } from "@/types/fuel";
import type { LatLng } from "@/types/navigation";
import type { Station } from "@/types/station";

const StationsMap = dynamic(() => import("@/components/stations-map"), {
  ssr: false,
  loading: () => <div className="h-full w-full animate-pulse bg-sunk" />,
});

// Combustíveis que aparecem nos botões do topo, na ordem que o motorista mais procura
const FUEL_CHOICES: FuelType[] = ["REGULAR_GASOLINE", "ETHANOL", "DIESEL_S10", "DIESEL", "PREMIUM_GASOLINE"];

type Loaded = { station: Station; fuels: Fuel[] };
type Gps = { kind: "waiting" } | { kind: "ok"; position: LatLng } | { kind: "outside" } | { kind: "off"; message: string };

export function StationsMapView() {
  const [data, setData] = useState<Loaded[] | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [fuel, setFuel] = useState<FuelType>("REGULAR_GASOLINE");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [gps, setGps] = useState<Gps>({ kind: "waiting" });
  const [fitKey, setFitKey] = useState(0);
  const [locateKey, setLocateKey] = useState(0);

  // Todos os postos e os preços de cada um
  useEffect(() => {
    const controller = new AbortController();
    listAllStations(controller.signal)
      .then((stations) =>
        Promise.all(
          stations.map((station) =>
            getStationFuels(station.id, controller.signal)
              .then((r) => ({ station, fuels: r.fuels }))
              .catch(() => ({ station, fuels: [] as Fuel[] })),
          ),
        ),
      )
      .then(setData)
      .catch(() => {
        if (!controller.signal.aborted) setLoadError(true);
      });
    return () => controller.abort();
  }, []);

  // Posição em tempo real: o ponto azul anda junto com a pessoa
  useEffect(() => {
    if (!("geolocation" in navigator)) {
      setGps({ kind: "off", message: "Este navegador não tem GPS." });
      return;
    }
    const watch = navigator.geolocation.watchPosition(
      ({ coords }) => {
        const here = { latitude: coords.latitude, longitude: coords.longitude };
        // No computador a localização vem pelo IP e costuma cair fora do Maranhão: ignora
        setGps(insideMaranhao(here) ? { kind: "ok", position: here } : { kind: "outside" });
      },
      (error) =>
        setGps({
          kind: "off",
          message: error.code === error.PERMISSION_DENIED ? "Libere a localização para ver a distância até cada posto." : "Não deu para pegar sua localização.",
        }),
      { enableHighAccuracy: true, maximumAge: 5000, timeout: 20000 },
    );
    return () => navigator.geolocation.clearWatch(watch);
  }, []);

  const position = gps.kind === "ok" ? gps.position : null;

  const points: MapPoint[] = useMemo(
    () =>
      (data ?? []).map(({ station, fuels }) => {
        const f = fuels.find((x) => x.fuel === fuel && x.available);
        return { station, price: f ? f.price : null };
      }),
    [data, fuel],
  );

  const distanceTo = (station: Station) => (position ? distanceMeters(position, station.location) : null);

  // Mais barato entre os abertos com o combustível escolhido; mais perto entre os abertos
  const open = points.filter((p) => p.station.operatingStatus === "OPEN");
  const cheapest = open.filter((p) => p.price != null).sort((a, b) => a.price! - b.price!)[0] ?? null;
  const nearest = position ? [...open].sort((a, b) => distanceTo(a.station)! - distanceTo(b.station)!)[0] ?? null : null;
  const selected = points.find((p) => p.station.id === selectedId) ?? null;

  return (
    <div className="fixed inset-0 overflow-hidden bg-canvas">
      <div className="absolute inset-0">
        <StationsMap
          points={points}
          position={position}
          selectedId={selectedId}
          cheapestId={cheapest?.station.id ?? null}
          onSelect={setSelectedId}
          fitKey={fitKey}
          locateKey={locateKey}
        />
      </div>

      {/* Topo: marca, lista e escolha do combustível */}
      <div className="pointer-events-none absolute inset-x-0 top-0 z-[1000] flex flex-col gap-2 px-3 pt-[max(12px,env(safe-area-inset-top))]">
        <div className="pointer-events-auto flex items-center gap-2 rounded-2xl bg-surface/95 p-2 shadow-lg ring-1 ring-line backdrop-blur">
          <Link href="/" aria-label="FuelFinder, página inicial" className="shrink-0 rounded-xl p-1 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand">
            <LogoMark className="h-9 w-9" />
          </Link>
          <div className="min-w-0 flex-1 leading-tight">
            <h1 className="truncate font-display text-base font-bold text-ink">Postos no mapa</h1>
            <p className="truncate text-xs text-muted">
              {data === null ? "Carregando postos..." : `${points.length} postos · preço de hoje`}
            </p>
          </div>
          <Link
            href="/postos"
            className="flex h-10 shrink-0 items-center gap-1.5 rounded-xl px-3 text-sm font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft"
          >
            <List className="h-4 w-4" aria-hidden="true" /> Lista
          </Link>
        </div>
        <div role="radiogroup" aria-label="Combustível" className="pointer-events-auto -mx-3 flex gap-2 overflow-x-auto px-3 pb-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
          {FUEL_CHOICES.map((f) => (
            <button
              key={f}
              type="button"
              role="radio"
              aria-checked={fuel === f}
              onClick={() => setFuel(f)}
              className="h-9 shrink-0 rounded-full bg-surface px-4 text-sm font-semibold text-ink shadow ring-1 ring-line aria-checked:bg-ink aria-checked:text-canvas aria-checked:ring-ink"
            >
              {fuelLabel[f]}
            </button>
          ))}
        </div>
      </div>

      {/* Botões do mapa: minha localização e ver todos */}
      <div className="absolute right-3 z-[1000] flex flex-col gap-2" style={{ bottom: selected ? 236 : 200 }}>
        <button
          type="button"
          aria-label="Centralizar na minha localização"
          disabled={!position}
          onClick={() => setLocateKey((k) => k + 1)}
          className="grid h-12 w-12 place-items-center rounded-full bg-surface text-brand-strong shadow-lg ring-1 ring-line disabled:opacity-40"
        >
          <LocateFixed className="h-5 w-5" />
        </button>
        <button
          type="button"
          aria-label="Ver todos os postos"
          onClick={() => setFitKey((k) => k + 1)}
          className="grid h-12 w-12 place-items-center rounded-full bg-surface text-ink shadow-lg ring-1 ring-line"
        >
          <Maximize2 className="h-5 w-5" />
        </button>
      </div>

      {/* Folha de baixo: resumo, ou o posto escolhido com o botão de ir */}
      <div className="absolute inset-x-0 bottom-0 z-[1000] px-3 pb-[max(12px,env(safe-area-inset-bottom))]">
        <div className="mx-auto max-w-xl rounded-3xl bg-surface p-4 shadow-2xl ring-1 ring-line">
          {loadError ? (
            <p className="text-center font-semibold text-ink">Não deu para carregar os postos. Confira a conexão e recarregue.</p>
          ) : data === null ? (
            <div role="status" className="flex items-center justify-center gap-3 py-3 text-muted">
              <Spinner className="h-5 w-5" /> Carregando postos e preços...
            </div>
          ) : selected ? (
            <SelectedStation point={selected} fuel={fuel} distance={distanceTo(selected.station)} onClose={() => setSelectedId(null)} />
          ) : (
            <Summary
              fuel={fuel}
              cheapest={cheapest}
              nearest={nearest}
              nearestDistance={nearest ? distanceTo(nearest.station) : null}
              gps={gps}
              onSelect={setSelectedId}
            />
          )}
        </div>
      </div>
    </div>
  );
}

function Summary({
  fuel,
  cheapest,
  nearest,
  nearestDistance,
  gps,
  onSelect,
}: {
  fuel: FuelType;
  cheapest: MapPoint | null;
  nearest: MapPoint | null;
  nearestDistance: number | null;
  gps: Gps;
  onSelect: (id: string) => void;
}) {
  return (
    <div className="flex flex-col gap-3">
      <p className="text-sm text-muted">Toque num posto para ver o preço e ir até ele.</p>
      <div className="grid grid-cols-2 gap-2">
        <button
          type="button"
          disabled={!cheapest}
          onClick={() => cheapest && onSelect(cheapest.station.id)}
          className="min-w-0 rounded-2xl bg-lane/30 p-3 text-left ring-1 ring-lane disabled:opacity-50"
        >
          <span className="block text-xs font-semibold text-muted">Mais barato · {fuelLabel[fuel]}</span>
          <span className="mt-0.5 block truncate font-semibold text-ink">{cheapest ? cheapest.station.name : "Ninguém com preço"}</span>
          <span className="block font-display text-lg font-extrabold tabular-nums text-ink">{cheapest?.price != null ? formatPrice(cheapest.price) : "—"}</span>
        </button>
        <button
          type="button"
          disabled={!nearest}
          onClick={() => nearest && onSelect(nearest.station.id)}
          className="min-w-0 rounded-2xl bg-sunk p-3 text-left ring-1 ring-line disabled:opacity-60"
        >
          <span className="block text-xs font-semibold text-muted">Mais perto de você</span>
          <span className="mt-0.5 block truncate font-semibold text-ink">{nearest ? nearest.station.name : gpsText(gps)}</span>
          <span className="block font-display text-lg font-extrabold tabular-nums text-ink">{nearestDistance != null ? formatDistance(nearestDistance) : "—"}</span>
        </button>
      </div>
    </div>
  );
}

function gpsText(gps: Gps) {
  if (gps.kind === "waiting") return "Pegando sua localização...";
  if (gps.kind === "outside") return "GPS fora do Maranhão";
  if (gps.kind === "off") return "Localização desligada";
  return "—";
}

function SelectedStation({ point, fuel, distance, onClose }: { point: MapPoint; fuel: FuelType; distance: number | null; onClose: () => void }) {
  const { station, price } = point;
  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-start gap-3">
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="truncate font-display text-lg font-bold text-ink">{station.name}</h2>
            <StationStatus status={station.operatingStatus} />
          </div>
          <p className="truncate text-sm text-muted">
            {station.address.street}, {station.address.city}
          </p>
        </div>
        <button type="button" aria-label="Fechar" onClick={onClose} className="grid h-9 w-9 shrink-0 place-items-center rounded-full text-muted ring-1 ring-line hover:bg-sunk">
          <X className="h-4 w-4" />
        </button>
      </div>
      <dl className="grid grid-cols-2 gap-2">
        <div className="rounded-2xl bg-sunk px-3 py-2">
          <dt className="text-xs text-muted">{fuelLabel[fuel]}</dt>
          <dd className="font-display text-xl font-extrabold tabular-nums text-ink">{price != null ? formatPrice(price) : "Sem preço"}</dd>
        </div>
        <div className="rounded-2xl bg-sunk px-3 py-2">
          <dt className="text-xs text-muted">Distância em linha reta</dt>
          <dd className="font-display text-xl font-extrabold tabular-nums text-ink">{distance != null ? formatDistance(distance) : "—"}</dd>
        </div>
      </dl>
      <div className="grid grid-cols-[1fr_auto] gap-2">
        <Link
          href={`/postos/${station.id}/rota`}
          className="flex h-12 items-center justify-center gap-2 rounded-full bg-brand font-semibold text-on-brand transition-colors hover:bg-brand-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2"
        >
          <Navigation className="h-5 w-5" aria-hidden="true" /> Ir agora
        </Link>
        <Link
          href={`/postos/${station.id}`}
          className="flex h-12 items-center justify-center rounded-full px-5 font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft"
        >
          Ver posto
        </Link>
      </div>
    </div>
  );
}
