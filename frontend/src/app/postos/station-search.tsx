"use client";

import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { LocateFixed } from "lucide-react";
import { CardPrices } from "@/components/card-prices";
import { NearbyStations } from "@/components/nearby-stations";
import { StationCover } from "@/components/station-cover";
import { StationStatus } from "@/components/station-status";
import { AIVoiceInput } from "@/components/ui/ai-voice-input";
import { Alert } from "@/components/ui/alert";
import { Spinner } from "@/components/ui/spinner";
import { relevantWords } from "@/lib/search-words";
import { searchSimilar, searchStations } from "@/lib/station-api";
import { formatHours } from "@/lib/station-format";
import { useAutoRefresh } from "@/lib/use-auto-refresh";
import { useVoiceSearch } from "@/lib/use-voice-search";
import type { Station } from "@/types/station";

const DEBOUNCE_MS = 350;

// Por enquanto o backend só tem posto de combustível. Eletroposto e híbrido
// ficam no seletor, mas mostram "em breve" até o cadastro ter esse campo.
const TYPES = [
  { value: "posto", label: "Posto" },
  { value: "eletroposto", label: "Eletroposto" },
  { value: "hibrido", label: "Híbrido" },
] as const;
type StationType = (typeof TYPES)[number]["value"];

export function StationSearch() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  // Texto e tipo ficam na URL (?q=&tipo=), assim dá pra recarregar ou mandar o link da busca.
  const [query, setQuery] = useState(searchParams.get("q") ?? "");
  const [type, setType] = useState<StationType>(
    (TYPES.find((t) => t.value === searchParams.get("tipo"))?.value ?? "posto") as StationType,
  );
  const [debounced, setDebounced] = useState(query);
  // "Perto de mim": troca a busca por texto pela lista por distância (GET /stations/nearby).
  const [near, setNear] = useState(false);
  const [stations, setStations] = useState<Station[]>([]);
  const [similar, setSimilar] = useState(false);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState(false);
  const current = useRef<AbortController | null>(null);

  const voice = useVoiceSearch((text) => setQuery(text));

  // Espera a pessoa parar de digitar antes de buscar, pra não mandar uma requisição por letra.
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(query), DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    const params = new URLSearchParams();
    if (debounced.trim()) params.set("q", debounced.trim());
    if (type !== "posto") params.set("tipo", type);
    router.replace(params.size ? `${pathname}?${params}` : pathname, { scroll: false });
  }, [debounced, type, pathname, router]);

  // silent = atualização automática: não troca a lista pelos blocos de carregando.
  const load = useCallback(
    async (silent: boolean) => {
      // Se o texto mudar no meio da busca, cancela a anterior pra resposta velha não sobrescrever a nova.
      current.current?.abort();
      const controller = new AbortController();
      current.current = controller;
      if (!silent) setLoading(true);
      setError(false);

      try {
        const result = await searchStations(debounced, 0, controller.signal);
        let items = result.items;
        let isSimilar = false;

        // Nada com a frase inteira? Tenta palavra por palavra e mostra os parecidos.
        const words = relevantWords(debounced);
        if (items.length === 0 && words.length > 0) {
          items = await searchSimilar(words, controller.signal);
          isSimilar = items.length > 0;
        }

        setStations(items);
        setSimilar(isSimilar);
        setTotal(isSimilar ? items.length : result.total);
        setPage(0);
      } catch {
        if (!controller.signal.aborted && !silent) setError(true);
      } finally {
        if (!controller.signal.aborted) setLoading(false);
      }
    },
    [debounced],
  );

  useEffect(() => {
    if (type !== "posto") return;
    load(false);
    return () => current.current?.abort();
  }, [load, type]);

  // refreshKey faz os preços dos cartões buscarem de novo junto com a lista
  const [refreshKey, setRefreshKey] = useState(0);
  useAutoRefresh(() => {
    if (type === "posto" && page === 0) load(true);
    setRefreshKey((k) => k + 1);
  });

  async function loadMore() {
    setLoadingMore(true);
    try {
      const result = await searchStations(debounced, page + 1);
      setStations((list) => [...list, ...result.items]);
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
      <div role="group" aria-label="Tipo de posto" className="flex gap-2 overflow-x-auto pb-1">
        {TYPES.map((t) => (
          <button
            key={t.value}
            type="button"
            aria-pressed={type === t.value}
            onClick={() => setType(t.value)}
            className="h-10 shrink-0 rounded-full px-4 text-sm font-semibold ring-1 ring-line transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand aria-pressed:bg-brand aria-pressed:text-on-brand aria-pressed:ring-brand"
          >
            {t.label}
          </button>
        ))}
        <button
          type="button"
          aria-pressed={near}
          onClick={() => setNear((n) => !n)}
          className="ml-auto flex h-10 shrink-0 items-center gap-2 rounded-full px-4 text-sm font-semibold text-brand-strong ring-1 ring-line transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand aria-pressed:bg-ink aria-pressed:text-canvas aria-pressed:ring-ink"
        >
          <LocateFixed className="h-4 w-4" aria-hidden="true" /> Perto de mim
        </button>
      </div>

      <label htmlFor="busca" className="sr-only">
        Buscar postos
      </label>
      <div className="relative mt-4">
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
          onChange={(e) => {
            setQuery(e.target.value);
            setNear(false);
          }}
          placeholder="Ex.: Litorânea, São Luís, Ipiranga"
          maxLength={100}
          autoComplete="off"
          className="h-14 w-full rounded-full border border-line bg-surface pl-12 pr-16 text-base text-ink outline-none transition-colors placeholder:text-muted/70 focus:border-brand focus:ring-4 focus:ring-brand/15"
        />
        {voice.supported ? (
          <button
            type="button"
            onClick={voice.listening ? voice.stop : voice.start}
            aria-label={voice.listening ? "Parar de ouvir" : "Buscar por voz"}
            aria-pressed={voice.listening}
            className={`absolute right-2 top-1/2 grid h-10 w-10 -translate-y-1/2 place-items-center rounded-full transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand ${
              voice.listening ? "animate-pulse bg-danger text-on-brand" : "text-brand-strong hover:bg-brand-soft"
            }`}
          >
            <svg viewBox="0 0 24 24" aria-hidden="true" className="h-5 w-5">
              <rect x="9" y="3" width="6" height="11" rx="3" fill="currentColor" />
              <path d="M5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
            </svg>
          </button>
        ) : null}
      </div>
      {voice.listening ? (
        <AIVoiceInput listening onToggle={voice.stop} className="mt-2 rounded-2xl bg-surface ring-1 ring-line" />
      ) : voice.error ? (
        <p role="status" className="mt-2 text-sm text-danger">
          {voice.error}
        </p>
      ) : null}

      <div className="mt-6" aria-live="polite">
        {type !== "posto" ? (
          <ComingSoon type={type} />
        ) : near ? (
          <NearbyStations refreshKey={refreshKey} />
        ) : loading ? (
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
              {similar
                ? `Não achei "${debounced.trim()}" exatamente. Esses são parecidos:`
                : total === 1
                  ? "1 posto encontrado"
                  : `${total} postos encontrados`}
            </p>
            <ul className="grid gap-4 sm:grid-cols-2">
              {stations.map((station) => (
                <li key={station.id}>
                  <StationCard station={station} refreshKey={refreshKey} />
                </li>
              ))}
            </ul>
            {!similar && stations.length < total ? (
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

function StationCard({ station, refreshKey }: { station: Station; refreshKey: number }) {
  return (
    <Link
      href={`/postos/${station.id}`}
      className="block overflow-hidden rounded-2xl bg-surface ring-1 ring-line transition-shadow hover:ring-brand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
    >
      <StationCover seed={station.brand ?? station.name} className="aspect-[16/7] w-full" />
      <div className="p-4">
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
        <CardPrices stationId={station.id} refreshKey={refreshKey} />
      </div>
    </Link>
  );
}

function ListSkeleton() {
  return (
    <div aria-busy="true" aria-label="Carregando postos" className="grid gap-4 sm:grid-cols-2">
      {[0, 1, 2, 3].map((i) => (
        <div key={i} className="h-64 animate-pulse rounded-2xl bg-sunk" />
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

function ComingSoon({ type }: { type: StationType }) {
  return (
    <div className="rounded-2xl bg-sunk p-6 text-center">
      <p className="font-semibold text-ink">
        {type === "eletroposto" ? "Eletropostos chegando em breve" : "Postos híbridos chegando em breve"}
      </p>
      <p className="mt-1 text-sm text-muted">
        {type === "eletroposto"
          ? "Logo dá pra achar onde carregar o carro elétrico."
          : "Logo dá pra achar postos com combustível e carregador no mesmo lugar."}
      </p>
    </div>
  );
}
