"use client";

import { useEffect, useState } from "react";
import { getPriceHistory, getStationFuels } from "@/lib/fuel-api";
import { formatPrice, fuelLabel } from "@/lib/fuel-format";
import type { FuelType, PriceHistory as History } from "@/types/fuel";

// Histórico de preço dos últimos 30 dias, por combustível, em linha simples (SVG).
export function PriceHistory({ stationId }: { stationId: string }) {
  const [types, setTypes] = useState<FuelType[]>([]);
  const [fuel, setFuel] = useState<FuelType | null>(null);
  const [history, setHistory] = useState<History | null>(null);

  useEffect(() => {
    getStationFuels(stationId)
      .then((f) => {
        const list = f.fuels.map((x) => x.fuel);
        setTypes(list);
        setFuel(list[0] ?? null);
      })
      .catch(() => {});
  }, [stationId]);

  useEffect(() => {
    if (!fuel) return;
    setHistory(null);
    getPriceHistory(stationId, fuel, 30).then(setHistory).catch(() => {});
  }, [stationId, fuel]);

  if (types.length === 0) return null;

  const points = history?.points ?? [];
  const prices = points.map((p) => p.price);
  const min = Math.min(...prices);
  const max = Math.max(...prices);
  const span = max - min || 1;
  const W = 300;
  const H = 80;
  const coords = points.map((p, i) => [
    points.length === 1 ? W / 2 : (i / (points.length - 1)) * W,
    H - 8 - ((p.price - min) / span) * (H - 16),
  ]);

  return (
    <section className="mt-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold text-ink">Histórico de preços</h2>
        <select
          aria-label="Combustível"
          value={fuel ?? ""}
          onChange={(e) => setFuel(e.target.value as FuelType)}
          className="h-10 rounded-xl border border-line bg-surface px-3 text-sm text-ink"
        >
          {types.map((t) => <option key={t} value={t}>{fuelLabel[t]}</option>)}
        </select>
      </div>
      <div className="mt-3 rounded-2xl bg-surface p-5 ring-1 ring-line">
        {!history ? (
          <p className="text-muted">Carregando...</p>
        ) : points.length === 0 ? (
          <p className="text-muted">Sem mudanças de preço nos últimos 30 dias.</p>
        ) : (
          <>
            <svg viewBox={`0 0 ${W} ${H}`} className="h-24 w-full" role="img" aria-label={`Preço de ${fuel ? fuelLabel[fuel] : ""} nos últimos 30 dias`}>
              <polyline points={coords.map((c) => c.join(",")).join(" ")} fill="none" stroke="oklch(var(--brand))" strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round" />
              {coords.map(([x, y], i) => <circle key={i} cx={x} cy={y} r="3.5" fill="oklch(var(--brand))" />)}
            </svg>
            <ul className="mt-3 divide-y divide-line text-sm">
              {[...points].reverse().slice(0, 6).map((p, i) => (
                <li key={i} className="flex justify-between py-2">
                  <span className="text-muted">{new Date(p.changedAt).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" })}</span>
                  <span className="font-semibold tabular-nums text-ink">
                    {formatPrice(p.price)}
                    {p.previousPrice !== null ? (
                      <span className={`ml-2 text-xs ${p.price > p.previousPrice ? "text-danger" : "text-success"}`}>
                        {p.price > p.previousPrice ? "▲" : "▼"} {formatPrice(Math.abs(p.price - p.previousPrice))}
                      </span>
                    ) : null}
                  </span>
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
    </section>
  );
}
