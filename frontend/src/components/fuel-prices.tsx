"use client";

import { useEffect, useState, type FormEvent } from "react";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { estimateLiters, getStationFuels } from "@/lib/fuel-api";
import { formatPrice, formatUpdatedAt, fuelLabel } from "@/lib/fuel-format";
import type { Fuel, FuelEstimate, FuelType } from "@/types/fuel";

// "Cardápio" de preços do posto + calculadora de quantos litros dá com X reais.
export function FuelPrices({ stationId, refreshKey }: { stationId: string; refreshKey: number }) {
  const [fuels, setFuels] = useState<Fuel[] | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    getStationFuels(stationId, controller.signal)
      .then((result) => {
        setFuels(result.fuels);
        setError(false);
      })
      .catch(() => {
        if (!controller.signal.aborted) setError(true);
      });
    return () => controller.abort();
  }, [stationId, refreshKey]);

  return (
    <section aria-labelledby="precos" className="mt-8">
      <h2 id="precos" className="text-xl font-bold text-ink">
        Preços
      </h2>

      {error ? (
        <p className="mt-3 text-sm text-muted">Não deu pra carregar os preços agora.</p>
      ) : fuels === null ? (
        <div role="status" className="mt-3 flex items-center gap-2 text-sm text-muted">
          <Spinner className="h-4 w-4" /> Carregando preços...
        </div>
      ) : fuels.length === 0 ? (
        <p className="mt-3 rounded-2xl bg-sunk p-4 text-sm text-muted">
          Esse posto ainda não publicou preços.
        </p>
      ) : (
        <>
          <ul className="mt-3 divide-y divide-line rounded-2xl bg-surface ring-1 ring-line">
            {fuels.map((fuel) => (
              <li key={fuel.fuel} className="flex items-center justify-between gap-3 px-5 py-4">
                <div>
                  <p className="font-semibold text-ink">{fuelLabel[fuel.fuel]}</p>
                  <p className="text-xs text-muted">
                    {formatUpdatedAt(fuel.priceUpdatedAt)}
                    {fuel.stale ? " · pode estar desatualizado" : ""}
                  </p>
                </div>
                {fuel.available ? (
                  <p className="text-xl font-extrabold tabular-nums text-ink">{formatPrice(fuel.price)}</p>
                ) : (
                  <span className="rounded-full bg-danger/10 px-3 py-1 text-xs font-semibold text-danger">
                    Em falta
                  </span>
                )}
              </li>
            ))}
          </ul>
          <LitersCalculator stationId={stationId} fuels={fuels.filter((f) => f.available)} />
        </>
      )}
    </section>
  );
}

function LitersCalculator({ stationId, fuels }: { stationId: string; fuels: Fuel[] }) {
  const [fuel, setFuel] = useState<FuelType | "">(fuels[0]?.fuel ?? "");
  const [amount, setAmount] = useState("100");
  const [result, setResult] = useState<FuelEstimate | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  if (fuels.length === 0) return null;

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const value = Number(amount.replace(",", "."));
    if (!fuel || !(value >= 1 && value <= 10000)) {
      setMessage("Digite um valor entre R$ 1 e R$ 10.000.");
      return;
    }
    setLoading(true);
    setMessage(null);
    try {
      setResult(await estimateLiters(stationId, fuel, value));
    } catch (error) {
      setResult(null);
      setMessage(
        error instanceof ApiError && error.code === "FUEL_UNAVAILABLE"
          ? "Esse combustível está em falta agora."
          : "Não deu pra calcular agora.",
      );
    } finally {
      setLoading(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="mt-4 rounded-2xl bg-brand-soft p-5">
      <p className="font-semibold text-ink">Quanto dá pra abastecer?</p>
      <div className="mt-3 flex flex-col gap-3 sm:flex-row">
        <label className="sr-only" htmlFor="combustivel">
          Combustível
        </label>
        <select
          id="combustivel"
          value={fuel}
          onChange={(e) => setFuel(e.target.value as FuelType)}
          className="h-12 rounded-2xl border border-line bg-surface px-3 text-base text-ink focus:border-brand focus:outline-none focus:ring-4 focus:ring-brand/15"
        >
          {fuels.map((f) => (
            <option key={f.fuel} value={f.fuel}>
              {fuelLabel[f.fuel]}
            </option>
          ))}
        </select>
        <label className="sr-only" htmlFor="valor">
          Valor em reais
        </label>
        <div className="relative flex-1">
          <span className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-muted">R$</span>
          <input
            id="valor"
            inputMode="decimal"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            className="h-12 w-full rounded-2xl border border-line bg-surface pl-11 pr-3 text-base text-ink focus:border-brand focus:outline-none focus:ring-4 focus:ring-brand/15"
          />
        </div>
        <button
          type="submit"
          disabled={loading}
          className="h-12 rounded-full bg-brand px-6 font-semibold text-on-brand transition-colors hover:bg-brand-strong focus-visible:outline-none focus-visible:ring-4 focus-visible:ring-brand/30 disabled:opacity-60"
        >
          {loading ? "Calculando..." : "Calcular"}
        </button>
      </div>
      <div aria-live="polite">
        {result ? (
          <p className="mt-3 text-ink">
            Dá uns <strong className="text-2xl tabular-nums">{result.liters.toLocaleString("pt-BR")} L</strong> de{" "}
            {fuelLabel[result.fuel].toLowerCase()} a {formatPrice(result.price)}.
            {result.warning ? <span className="block text-sm text-muted">{result.warning}</span> : null}
          </p>
        ) : null}
        {message ? <p className="mt-3 text-sm text-danger">{message}</p> : null}
      </div>
    </form>
  );
}
