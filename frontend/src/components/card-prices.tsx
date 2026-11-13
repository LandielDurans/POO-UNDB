"use client";

import { useEffect, useState } from "react";
import { getStationFuels } from "@/lib/fuel-api";
import { formatPrice } from "@/lib/fuel-format";
import type { Fuel } from "@/types/fuel";

// Resumo de preço no cartão da lista: gasolina comum e etanol, que é o que o motorista mais compara.
const SHOWN = [
  { fuel: "REGULAR_GASOLINE", short: "Gasolina" },
  { fuel: "ETHANOL", short: "Etanol" },
  { fuel: "DIESEL_S10", short: "Diesel S10" },
] as const;

export function CardPrices({ stationId, refreshKey }: { stationId: string; refreshKey: number }) {
  const [fuels, setFuels] = useState<Fuel[] | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    getStationFuels(stationId, controller.signal)
      .then((result) => setFuels(result.fuels))
      .catch(() => {
        if (!controller.signal.aborted) setFuels([]);
      });
    return () => controller.abort();
  }, [stationId, refreshKey]);

  if (fuels === null) return <div className="mt-3 h-12 animate-pulse rounded-xl bg-sunk" />;

  const shown = SHOWN.map((s) => ({ ...s, data: fuels.find((f) => f.fuel === s.fuel && f.available) })).filter(
    (s) => s.data,
  );

  if (shown.length === 0) return <p className="mt-3 text-sm text-muted">Sem preço publicado ainda</p>;

  return (
    <dl className="mt-3 flex gap-2">
      {shown.slice(0, 2).map((s) => (
        <div key={s.fuel} className="flex-1 rounded-xl bg-sunk px-3 py-2">
          <dt className="text-xs text-muted">{s.short}</dt>
          <dd className="font-extrabold tabular-nums text-ink">{formatPrice(s.data!.price)}</dd>
        </div>
      ))}
    </dl>
  );
}
