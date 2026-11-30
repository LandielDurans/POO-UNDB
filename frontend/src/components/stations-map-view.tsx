"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { List, LocateFixed, MapPin, Maximize2, Navigation, UserRound, X } from "lucide-react";
import { getSession } from "@/lib/session";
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

      {/* Topo, como no Google Maps: busca, lista, conta e escolha do combustível */}
      <div className="pointer-events-none absolute inset-x-0 top-0 z-[1000] flex flex-col gap-2 px-3 pt-[max(12px,env(safe-area-inset-top))]">
        <h1 className="sr-only">FuelFinder: postos de combustível no mapa</h1>
        <SearchBar points={points} loading={data === null} onPick={setSelectedId} />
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

// Sem acento e minúsculo, para "renascenca" achar "Renascença"
const normalize = (text: string) => text.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

// Barra de busca flutuante, como a do Google Maps: digita, escolhe o posto e o mapa vai até ele
function SearchBar({ points, loading, onPick }: { points: MapPoint[]; loading: boolean; onPick: (id: string) => void }) {
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const [logged, setLogged] = useState(false);
  useEffect(() => setLogged(Boolean(getSession())), []);

  const term = normalize(query.trim());
  const matches = term
    ? points
        .filter(({ station }) =>
          normalize(`${station.name} ${station.brand ?? ""} ${station.address.street} ${station.address.city}`).includes(term),
        )
        .slice(0, 6)
    : [];

  function pick(id: string) {
    onPick(id);
    setQuery("");
    setOpen(false);
    if (document.activeElement instanceof HTMLElement) document.activeElement.blur();
  }

  return (
    <div className="pointer-events-auto relative">
      <div className="flex items-center gap-1 rounded-full bg-surface py-1.5 pl-2 pr-1.5 shadow-lg ring-1 ring-line">
        <LogoMark className="h-8 w-8 shrink-0" />
        <label htmlFor="busca-mapa" className="sr-only">
          Buscar posto, rua ou bairro
        </label>
        <input
          id="busca-mapa"
          type="search"
          autoComplete="off"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && matches[0]) pick(matches[0].station.id);
            if (e.key === "Escape") setOpen(false);
          }}
          placeholder={loading ? "Carregando postos..." : "Buscar posto, rua ou bairro"}
          className="h-10 min-w-0 flex-1 bg-transparent px-2 text-base text-ink outline-none placeholder:text-muted [&::-webkit-search-cancel-button]:hidden"
        />
        {query ? (
          <button type="button" aria-label="Limpar busca" onClick={() => setQuery("")} className="grid h-10 w-10 shrink-0 place-items-center rounded-full text-muted hover:bg-sunk">
            <X className="h-5 w-5" />
          </button>
        ) : null}
        <Link href="/postos" aria-label="Ver lista de postos" className="grid h-10 w-10 shrink-0 place-items-center rounded-full text-ink hover:bg-sunk">
          <List className="h-5 w-5" />
        </Link>
        <Link
          href={logged ? "/conta" : "/login"}
          aria-label={logged ? "Minha conta" : "Entrar"}
          className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-brand text-on-brand hover:bg-brand-strong"
        >
          <UserRound className="h-5 w-5" />
        </Link>
      </div>

      {open && term ? (
        <ul className="mt-2 max-h-72 overflow-y-auto rounded-2xl bg-surface p-1 shadow-xl ring-1 ring-line">
          {matches.length === 0 ? (
            <li className="px-3 py-3 text-sm text-muted">Nenhum posto com “{query.trim()}”.</li>
          ) : (
            matches.map(({ station, price }) => (
              <li key={station.id}>
                <button type="button" onClick={() => pick(station.id)} className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left hover:bg-sunk">
                  <MapPin className="h-4 w-4 shrink-0 text-brand" aria-hidden="true" />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-semibold text-ink">{station.name}</span>
                    <span className="block truncate text-xs text-muted">
                      {station.address.street}, {station.address.city}
                    </span>
                  </span>
                  <span className="shrink-0 font-display font-extrabold tabular-nums text-ink">{price != null ? formatPrice(price) : ""}</span>
                </button>
              </li>
            ))
          )}
        </ul>
      ) : null}
    </div>
  );
}
