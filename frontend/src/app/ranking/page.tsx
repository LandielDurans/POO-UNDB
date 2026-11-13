"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { SiteHeader } from "@/components/site-header";
import { Stars } from "@/components/station-reviews";
import { StationStatus } from "@/components/station-status";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { formatPrice, fuelLabel } from "@/lib/fuel-format";
import { getRanking } from "@/lib/review-api";
import { FUEL_TYPES, type FuelType } from "@/types/fuel";
import type { Ranking, RankingCriterion } from "@/types/review";

// Centro de São Luís, usado quando a pessoa não libera a localização.
const FALLBACK = { latitude: -2.5307, longitude: -44.3068 };

const criteria: { value: RankingCriterion; label: string }[] = [
  { value: "BEST_VALUE", label: "Melhor custo-benefício" },
  { value: "CHEAPEST", label: "Mais barato" },
  { value: "NEAREST", label: "Mais perto" },
];

const km = (m: number) => (m < 1000 ? `${m} m` : `${(m / 1000).toFixed(1).replace(".", ",")} km`);
const selectCls = "h-11 rounded-xl border border-line bg-surface px-3 text-sm text-ink";

export default function RankingPage() {
  const router = useRouter();
  const [pos, setPos] = useState<{ latitude: number; longitude: number } | null>(null);
  const [usingFallback, setUsingFallback] = useState(false);
  const [criterion, setCriterion] = useState<RankingCriterion>("BEST_VALUE");
  const [fuel, setFuel] = useState<FuelType | "">("");
  const [radius, setRadius] = useState(10);
  const [ranking, setRanking] = useState<Ranking | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    document.title = "Ranking · FuelFinder";
    const fallback = () => {
      setUsingFallback(true);
      setPos(FALLBACK);
    };
    if (!navigator.geolocation) return fallback();
    navigator.geolocation.getCurrentPosition(
      (p) => setPos({ latitude: p.coords.latitude, longitude: p.coords.longitude }),
      fallback,
      { timeout: 8000 },
    );
  }, []);

  const load = useCallback(() => {
    if (!pos) return;
    setRanking(null);
    setError(null);
    getRanking({ ...pos, radiusKm: radius, criterion, fuel: fuel || undefined })
      .then(setRanking)
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) router.replace("/login?next=/ranking");
        else setError("Não deu pra montar o ranking. Tente de novo.");
      });
  }, [pos, radius, criterion, fuel, router]);

  useEffect(load, [load]);

  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <h1 className="text-3xl font-bold tracking-tight text-ink">Ranking de postos</h1>
        <p className="mt-2 text-muted">Os postos perto de você, comparando preço, distância e avaliações.</p>

        <div className="mt-6 flex flex-wrap gap-3">
          <select aria-label="Critério" className={selectCls} value={criterion} onChange={(e) => setCriterion(e.target.value as RankingCriterion)}>
            {criteria.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
          </select>
          <select aria-label="Combustível" className={selectCls} value={fuel} onChange={(e) => setFuel(e.target.value as FuelType | "")}>
            <option value="">Todos os combustíveis</option>
            {FUEL_TYPES.map((t) => <option key={t} value={t}>{fuelLabel[t]}</option>)}
          </select>
          <select aria-label="Raio" className={selectCls} value={radius} onChange={(e) => setRadius(Number(e.target.value))}>
            {[2, 5, 10, 20, 50].map((r) => <option key={r} value={r}>Até {r} km</option>)}
          </select>
        </div>
        {usingFallback ? (
          <p className="mt-3 text-sm text-muted">Sem acesso à sua localização: usando o centro de São Luís.</p>
        ) : null}

        <div className="mt-6">
          {error ? <Alert tone="error" title={error} /> : null}
          {!ranking && !error ? (
            <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Montando o ranking...</div>
          ) : null}
          {ranking && ranking.items.length === 0 ? (
            <p className="rounded-2xl bg-sunk p-6 text-center text-muted">Nenhum posto nesse raio. Tente aumentar a distância.</p>
          ) : null}
          <ol className="flex flex-col gap-3">
            {ranking?.items.map((item) => (
              <li key={item.station.id}>
                <Link href={`/postos/${item.station.id}`} className="flex gap-4 rounded-2xl bg-surface p-4 ring-1 ring-line transition-colors hover:ring-brand">
                  <span className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-brand text-lg font-bold text-on-brand">{item.position}</span>
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="truncate font-semibold text-ink">{item.station.name}</p>
                      <StationStatus status={item.station.operatingStatus} />
                    </div>
                    <p className="truncate text-sm text-muted">{item.station.address.street} · {km(item.distanceMeters)}</p>
                    <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
                      {item.price !== null ? <span className="font-semibold text-ink">{formatPrice(item.price)}</span> : null}
                      {item.averageRating !== null ? (
                        <span className="flex items-center gap-1"><Stars value={item.averageRating} size="text-sm" /> {item.averageRating.toFixed(1).replace(".", ",")}</span>
                      ) : <span className="text-muted">sem avaliações</span>}
                      {item.score !== null ? <span className="text-muted">nota {item.score.toFixed(0)}/100</span> : null}
                      {item.priceInfo === "MISSING" ? <span className="text-muted">sem preço</span> : null}
                    </div>
                  </div>
                </Link>
              </li>
            ))}
          </ol>
        </div>
      </main>
    </div>
  );
}
