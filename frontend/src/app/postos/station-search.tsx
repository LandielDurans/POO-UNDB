"use client";

import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { StationStatus } from "@/components/station-status";
import { formatHours } from "@/lib/station-format";
import { searchStations } from "@/lib/station-api";
import type { Station } from "@/types/station";

const DEBOUNCE_MS = 350;

export function StationSearch() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  // O texto fica na URL (?q=), assim dá pra recarregar ou mandar o link da busca.
  const [query, setQuery] = useState(searchParams.get("q") ?? "");
  const [debounced, setDebounced] = useState(query);
  const [stations, setStations] = useState<Station[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState(false);

  // Espera a pessoa parar de digitar antes de buscar, pra não mandar uma requisição por letra.
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(query), DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    const params = new URLSearchParams();
    if (debounced.trim()) params.set("q", debounced.trim());
    router.replace(params.size ? `${pathname}?${params}` : pathname, { scroll: false });

    // Se o texto mudar no meio da busca, cancela a anterior pra resposta velha não sobrescrever a nova.
    const controller = new AbortController();
    setLoading(true);
    setError(false);
    searchStations(debounced, 0, controller.signal)
      .then((result) => {
        setStations(result.items);
        setTotal(result.total);
        setPage(0);
      })
      .catch(() => {
        if (!controller.signal.aborted) setError(true);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [debounced, pathname, router]);

  async function loadMore() {
    setLoadingMore(true);
    try {
      const result = await searchStations(debounced, page + 1);
      setStations((current) => [...current, ...result.items]);
      setPage(result.page);
      setTotal(result.total);
    } catch {
      setError(true);
    } finally {
      setLoadingMore(false);
    }
  }

  return (
    <div className="mt-6">
      <label htmlFor="busca" className="sr-only">
        Buscar postos
      </label>
      <div className="relative">
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-muted"
        >
          <circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" strokeWidth="2" />
          <path d="m20 20-3.5-3.5" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
        </svg>
        <input
          id="busca"
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Ex.: Litorânea, São Luís, Ipiranga"
          maxLength={100}
          autoComplete="off"
          className="h-14 w-full rounded-full border border-line bg-surface pl-12 pr-4 text-base text-ink outline-none transition-colors placeholder:text-muted/70 focus:border-brand focus:ring-4 focus:ring-brand/15"
        />
      </div>

      <div className="mt-6" aria-live="polite">
        {loading ? (
          <ListSkeleton />
        ) : error ? (
          <Alert tone="error" title="Não deu pra buscar os postos">
            Confere se o backend tá rodando e tenta de novo.
          </Alert>
        ) : stations.length === 0 ? (
          <EmptyState query={debounced} />
        ) : (
          <>
            <p className="mb-3 text-sm text-muted">
              {total === 1 ? "1 posto encontrado" : `${total} postos encontrados`}
            </p>
            <ul className="flex flex-col gap-3">
              {stations.map((station) => (
                <li key={station.id}>
                  <StationCard station={station} />
                </li>
              ))}
            </ul>
            {stations.length < total ? (
              <button
                type="button"
                onClick={loadMore}
                disabled={loadingMore}
                className="mx-auto mt-6 flex h-12 items-center gap-2 rounded-full px-6 font-semibold text-brand-strong ring-1 ring-line transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand disabled:opacity-60"
              >
                {loadingMore ? <Spinner className="h-4 w-4" /> : null}
                Carregar mais
              </button>
            ) : null}
          </>
        )}
      </div>
    </div>
  );
}

function StationCard({ station }: { station: Station }) {
  return (
    <Link
      href={`/postos/${station.id}`}
      className="block rounded-2xl bg-surface p-4 ring-1 ring-line transition-shadow hover:ring-brand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand sm:p-5"
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-lg font-bold leading-snug text-ink">{station.name}</p>
          {station.brand ? <p className="text-sm font-medium text-brand-strong">{station.brand}</p> : null}
        </div>
        <StationStatus status={station.operatingStatus} />
      </div>
      <p className="mt-2 text-sm text-muted">
        {station.address.street}, {station.address.city} - {station.address.state}
      </p>
      <p className="mt-1 text-sm text-muted">Horário: {formatHours(station.openingHours)}</p>
    </Link>
  );
}

function ListSkeleton() {
  return (
    <div aria-busy="true" aria-label="Carregando postos" className="flex flex-col gap-3">
      {[0, 1, 2].map((i) => (
        <div key={i} className="h-28 animate-pulse rounded-2xl bg-sunk" />
      ))}
    </div>
  );
}

function EmptyState({ query }: { query: string }) {
  return (
    <div className="rounded-2xl bg-sunk p-6 text-center">
      <p className="font-semibold text-ink">
        {query.trim() ? `Nenhum posto encontrado para "${query.trim()}"` : "Nenhum posto cadastrado ainda"}
      </p>
      <p className="mt-1 text-sm text-muted">
        {query.trim() ? "Tenta outro nome, uma rua ou só a cidade." : "Os postos aparecem aqui assim que forem cadastrados."}
      </p>
    </div>
  );
}
