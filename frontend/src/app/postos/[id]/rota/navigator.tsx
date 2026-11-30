"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { ArrowLeft, Crosshair, List, Volume2, VolumeX } from "lucide-react";
import { ExternalNavLinks } from "@/components/external-nav-links";
import { ManeuverIcon } from "@/components/maneuver-icon";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import {
  calculateRoute,
  distanceMeters,
  formatDistance,
  formatDuration,
  nearestPoint,
  SAO_LUIS_CENTER,
} from "@/lib/navigation";
import { getSession } from "@/lib/session";
import type { ExternalLinks, LatLng, RouteResponse } from "@/types/navigation";

const RouteMap = dynamic(() => import("@/components/route-map"), {
  ssr: false,
  loading: () => <div className="h-full w-full animate-pulse bg-sunk" />,
});

// Regras sugeridas pelo backend (navigation-guide.md, seção 3):
const OFF_ROUTE_METERS = 50; // saiu da rota se ficar a mais de 50 m do traçado...
const OFF_ROUTE_READINGS = 2; // ...em duas leituras seguidas do GPS
const MIN_RECALC_MS = 10_000; // e no mínimo 10 s entre um recálculo e outro
const ARRIVED_METERS = 30;
// A primeira rota depois que o backend sobe pode estourar o tempo (conexão fria com o GraphHopper).
// Sem rota na tela, tenta de novo rápido algumas vezes antes de cair na espera de 30 s.
const QUICK_RETRIES = 3;
const QUICK_RETRY_MS = 3_000;
// Partida usada quando o GPS não está disponível (centro de São Luís).
const FALLBACK_ORIGIN: LatLng = SAO_LUIS_CENTER;
// Simulação: anda pelo traçado, um passo por segundo, terminando em ~60 s.
const SIM_STEP_MS = 1_000;
const SIM_TOTAL_STEPS = 60;

// fallback: o problema é a posição de partida (ex.: PC com localização pelo IP, fora do Maranhão)
// links: Google Maps/Waze que o backend manda quando não consegue calcular a rota.
type Problem = { title: string; detail: string; retry: boolean; fallback?: boolean; links?: ExternalLinks };
// Rota maior que isso a partir do GPS provavelmente é localização errada (comum em computador).
const SUSPICIOUS_ROUTE_METERS = 80_000;

export function Navigator({ stationId }: { stationId: string }) {
  const router = useRouter();
  const [position, setPosition] = useState<LatLng | null>(null);
  const [route, setRoute] = useState<RouteResponse | null>(null);
  const [problem, setProblem] = useState<Problem | null>(null);
  const [gpsError, setGpsError] = useState<string | null>(null);
  const [follow, setFollow] = useState(true);
  const [voice, setVoice] = useState(true);
  const [showList, setShowList] = useState(false);
  const [arrived, setArrived] = useState(false);
  const [simulating, setSimulating] = useState(false);
  const [manualOrigin, setManualOrigin] = useState(false);
  const [retryTick, setRetryTick] = useState(0);

  const attempts = useRef(0);
  const simRef = useRef(false);
  const manualRef = useRef(false);
  const lastCalc = useRef(0);
  const offRoute = useRef(0);
  const calculating = useRef(false);
  const spoken = useRef<number>(-1);

  // Rota precisa de login. Sem sessão, manda pro login e volta pra cá depois.
  useEffect(() => {
    if (!getSession()) router.replace(`/login?next=${encodeURIComponent(`/postos/${stationId}/rota`)}`);
  }, [router, stationId]);

  const recalculate = useCallback(
    async (origin: LatLng) => {
      if (calculating.current) return;
      calculating.current = true;
      lastCalc.current = Date.now();
      attempts.current += 1;
      try {
        setRoute(await calculateRoute(stationId, origin));
        setProblem(null);
        offRoute.current = 0;
        spoken.current = -1;
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          router.replace(`/login?next=${encodeURIComponent(`/postos/${stationId}/rota`)}`);
          return;
        }
        // em 503/504 a rota antiga continua na tela (setRoute não é chamado)
        setProblem(problemFor(error));
      } finally {
        calculating.current = false;
      }
    },
    [router, stationId],
  );

  // GPS em tempo real. A posição fica só no navegador e vai no corpo do POST.
  useEffect(() => {
    if (!("geolocation" in navigator)) {
      setGpsError("Esse navegador não tem localização.");
      return;
    }
    const watch = navigator.geolocation.watchPosition(
      (pos) => {
        // durante a simulação quem move o carro é ela; com partida manual, o GPS (errado) é ignorado
        if (simRef.current || manualRef.current) return;
        setGpsError(null);
        setPosition({ latitude: pos.coords.latitude, longitude: pos.coords.longitude });
      },
      (err) =>
        setGpsError(
          err.code === err.PERMISSION_DENIED
            ? "Libera a localização no navegador pra calcular a rota."
            : "Não consegui pegar sua localização. Confere se o GPS tá ligado.",
        ),
      { enableHighAccuracy: true, maximumAge: 2000, timeout: 15000 },
    );
    return () => navigator.geolocation.clearWatch(watch);
  }, []);

  // Primeira rota assim que o GPS responder.
  // Se falhou por instabilidade (503/504), tenta de novo depois de 30 s, como o backend pede (Retry-After).
  useEffect(() => {
    if (!position || route || calculating.current) return;
    const wait = attempts.current <= QUICK_RETRIES ? QUICK_RETRY_MS : 30_000;
    const canRetry = !problem || (problem.retry && Date.now() - lastCalc.current >= wait);
    if (canRetry) recalculate(position);
  }, [position, route, problem, recalculate, retryTick]);

  // Sem rota e com falha temporária: agenda a próxima tentativa mesmo se o GPS não mudar de lugar.
  useEffect(() => {
    if (route || !problem?.retry) return;
    const wait = attempts.current <= QUICK_RETRIES ? QUICK_RETRY_MS : 30_000;
    const timer = setTimeout(() => setRetryTick((t) => t + 1), wait);
    return () => clearTimeout(timer);
  }, [route, problem]);

  // Sem GPS, ou GPS do computador apontando para outro estado (localização pelo IP):
  // parte do centro de São Luís e, daqui pra frente, ignora o GPS.
  function startFromCityCenter() {
    manualRef.current = true;
    attempts.current = 0;
    setManualOrigin(true);
    setGpsError(null);
    setProblem(null);
    setRoute(null);
    setArrived(false);
    setPosition(FALLBACK_ORIGIN);
  }

  // Simulação: o "carro" anda pelo traçado da rota e o app dá as instruções como numa viagem real.
  useEffect(() => {
    simRef.current = simulating;
    if (!simulating || !route) return;
    const coords = route.geometry.coordinates;
    const step = Math.max(1, Math.ceil(coords.length / SIM_TOTAL_STEPS));
    let i = 0;
    const timer = setInterval(() => {
      i = Math.min(coords.length - 1, i + step);
      const [longitude, latitude] = coords[i];
      setPosition({ latitude, longitude });
      if (i === coords.length - 1) {
        clearInterval(timer);
        setSimulating(false);
      }
    }, SIM_STEP_MS);
    return () => clearInterval(timer);
  }, [simulating, route]);

  function startSimulation() {
    if (!route) return;
    const [longitude, latitude] = route.geometry.coordinates[0];
    setArrived(false);
    setFollow(true);
    spoken.current = -1;
    setPosition({ latitude, longitude });
    setSimulating(true);
  }

  // A cada leitura do GPS: em que trecho a pessoa está, se chegou, se saiu da rota.
  const progress = route && position ? nearestPoint(route.geometry.coordinates, position) : null;
  const currentIndex =
    route && progress
      ? Math.max(
          0,
          route.instructions.findIndex((ins) => progress.index <= ins.pointRange[1]),
        )
      : 0;

  useEffect(() => {
    if (!route || !position || !progress || arrived) return;

    const station = route.station.location;
    // Chegou: perto do posto, ou no fim do traçado (a rota termina na rua mais próxima,
    // que pode ficar algumas dezenas de metros do ponto cadastrado).
    const lastIndex = route.geometry.coordinates.length - 1;
    const atRouteEnd = progress.index >= lastIndex - 1 && progress.distance <= OFF_ROUTE_METERS;
    if (distanceMeters(position, station) <= ARRIVED_METERS || atRouteEnd) {
      setArrived(true);
      return;
    }

    offRoute.current = progress.distance > OFF_ROUTE_METERS ? offRoute.current + 1 : 0;
    if (offRoute.current >= OFF_ROUTE_READINGS && Date.now() - lastCalc.current >= MIN_RECALC_MS) {
      recalculate(position);
    }
  }, [position, route, progress, arrived, recalculate]);

  // Fala a instrução nova, igual app de navegação.
  const instruction = route?.instructions[currentIndex];
  useEffect(() => {
    if (!voice || !instruction || spoken.current === currentIndex) return;
    if (!("speechSynthesis" in window)) return;
    spoken.current = currentIndex;
    speak(instruction.text);
  }, [voice, instruction, currentIndex]);

  useEffect(() => {
    if (arrived && voice) speak("Você chegou ao posto.");
  }, [arrived, voice]);

  const left = route && !arrived ? route.instructions.slice(currentIndex) : [];
  const remaining = left.reduce((sum, ins) => sum + ins.distanceMeters, 0);
  const remainingTime = left.reduce((sum, ins) => sum + ins.durationSeconds, 0);
  const eta = new Date(Date.now() + remainingTime * 1000).toLocaleTimeString("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  });

  return (
    <div className="fixed inset-0 flex flex-col bg-canvas">
      <div className="relative flex-1">
        {route ? (
          <RouteMap route={route} position={position} follow={follow} />
        ) : (
          <Waiting
            gpsError={manualOrigin ? null : gpsError}
            problem={problem}
            stationId={stationId}
            onFallback={startFromCityCenter}
          />
        )}

        {/* Instrução atual, em cima do mapa */}
        {route && instruction ? (
          <div className="absolute inset-x-3 top-3 z-[500] flex items-center gap-3 rounded-2xl bg-brand-strong p-4 text-on-brand shadow-lg">
            <Link
              href={`/postos/${stationId}`}
              aria-label="Sair da navegação"
              className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-on-brand/15"
            >
              <ArrowLeft className="h-5 w-5" />
            </Link>
            {arrived ? (
              <p className="text-lg font-bold">Você chegou ao {route.station.name}!</p>
            ) : (
              <>
                <ManeuverIcon maneuver={instruction.maneuver} className="h-9 w-9 shrink-0 text-lane" />
                <div className="min-w-0">
                  <p className="text-sm text-on-brand/80">{formatDistance(instruction.distanceMeters)}</p>
                  <p className="text-lg font-bold leading-snug">{instruction.text}</p>
                </div>
              </>
            )}
          </div>
        ) : null}

        {route ? (
          <div className="absolute bottom-3 right-3 z-[500] flex flex-col gap-2">
            <MapButton label={voice ? "Desligar voz" : "Ligar voz"} onClick={() => setVoice((v) => !v)}>
              {voice ? <Volume2 className="h-5 w-5" /> : <VolumeX className="h-5 w-5" />}
            </MapButton>
            <MapButton label="Centralizar em mim" active={follow} onClick={() => setFollow((f) => !f)}>
              <Crosshair className="h-5 w-5" />
            </MapButton>
          </div>
        ) : null}
      </div>

      {/* Resumo embaixo: tempo, distância e chegada */}
      {route ? (
        <div className="z-[500] rounded-t-3xl bg-surface px-5 pb-5 pt-4 shadow-[0_-8px_24px_-12px_oklch(0.2_0.05_165/0.3)]">
          {problem ? (
            <p className="mb-3 rounded-xl bg-danger/10 p-3 text-sm text-ink">
              <strong>{problem.title}.</strong> {problem.detail}
            </p>
          ) : null}
          {!manualOrigin && !simulating && route.distanceMeters > SUSPICIOUS_ROUTE_METERS ? (
            <div className="mb-3 rounded-xl bg-lane/25 p-3 text-sm text-ink">
              <strong>Rota muito longa.</strong> Sua localização pode estar errada (comum no computador).
              <button type="button" onClick={startFromCityCenter} className="ml-1 font-semibold text-brand-strong underline">
                Partir do centro de São Luís
              </button>
            </div>
          ) : null}
          <div className="flex items-end justify-between gap-3">
            <div>
              <p className="text-2xl font-extrabold text-brand-strong">
                {arrived ? "Chegou!" : formatDuration(remainingTime)}
              </p>
              <p className="text-sm text-muted">
                {arrived ? "Bom abastecimento" : `${formatDistance(remaining)} · chega às ${eta}`}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setShowList((s) => !s)}
              aria-expanded={showList}
              className="flex h-11 items-center gap-2 rounded-full px-4 text-sm font-semibold text-brand-strong ring-1 ring-line"
            >
              <List className="h-4 w-4" /> Passos
            </button>
          </div>
          <p className="mt-1 truncate text-sm text-ink">{route.station.name}</p>

          {showList ? (
            <ol className="mt-4 max-h-56 divide-y divide-line overflow-y-auto">
              {route.instructions.map((ins, i) => (
                <li
                  key={i}
                  className={`flex items-center gap-3 py-3 ${i < currentIndex ? "opacity-40" : ""} ${
                    i === currentIndex ? "font-semibold text-brand-strong" : "text-ink"
                  }`}
                >
                  <ManeuverIcon maneuver={ins.maneuver} className="h-5 w-5 shrink-0" />
                  <span className="flex-1 text-sm">{ins.text}</span>
                  <span className="text-xs text-muted">{ins.distanceMeters ? formatDistance(ins.distanceMeters) : ""}</span>
                </li>
              ))}
            </ol>
          ) : null}

          {/* Navegação acontece aqui mesmo. A simulação percorre a rota para demonstrar sem sair dirigindo. */}
          <button
            type="button"
            onClick={() => (simulating ? setSimulating(false) : startSimulation())}
            aria-pressed={simulating}
            className={`mt-4 h-12 w-full rounded-full text-sm font-semibold ${
              simulating ? "bg-danger/10 text-danger" : "text-brand-strong ring-1 ring-line hover:bg-brand-soft"
            }`}
          >
            {simulating ? "Parar simulação" : arrived ? "Simular de novo" : "Simular trajeto"}
          </button>
          <ExternalNavLinks links={route.externalLinks} className="mt-3" />
        </div>
      ) : null}
    </div>
  );
}

function MapButton({
  label,
  active,
  onClick,
  children,
}: {
  label: string;
  active?: boolean;
  onClick: () => void;
  children: React.ReactNode;
}) {
  return (
    <button
      type="button"
      aria-label={label}
      aria-pressed={active}
      onClick={onClick}
      className={`grid h-12 w-12 place-items-center rounded-full shadow-lg ${
        active ? "bg-brand text-on-brand" : "bg-surface text-ink"
      }`}
    >
      {children}
    </button>
  );
}

function Waiting({
  gpsError,
  problem,
  stationId,
  onFallback,
}: {
  gpsError: string | null;
  problem: Problem | null;
  stationId: string;
  onFallback: () => void;
}) {
  // Falha temporária (ex.: primeira rota estourou o tempo) segue no "calculando", com nova tentativa automática.
  const message = gpsError ?? (problem && !problem.retry ? `${problem.title}. ${problem.detail}` : null);
  return (
    <div className="grid h-full place-items-center p-6 text-center">
      <div className="max-w-xs">
        {message ? (
          <>
            <p className="font-semibold text-ink">{message}</p>
            {gpsError || problem?.fallback ? (
              <button
                type="button"
                onClick={onFallback}
                className="mt-4 h-12 w-full rounded-full bg-brand px-5 font-semibold text-on-brand"
              >
                Partir do centro de São Luís
              </button>
            ) : null}
            <ExternalNavLinks links={problem?.links} className="mt-4" />
            <Link href={`/postos/${stationId}`} className="mt-4 inline-block font-semibold text-brand-strong underline">
              Voltar pro posto
            </Link>
          </>
        ) : (
          <div role="status" className="flex flex-col items-center gap-3 text-muted">
            <Spinner className="h-8 w-8 text-brand" />
            Pegando sua localização e calculando a rota...
          </div>
        )}
      </div>
    </div>
  );
}

// Voz do próprio navegador (speechSynthesis), sem biblioteca.
function speak(text: string) {
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = "pt-BR";
  window.speechSynthesis.cancel();
  window.speechSynthesis.speak(utterance);
}

function problemFor(error: unknown): Problem {
  if (!(error instanceof ApiError)) return { title: "Erro inesperado", detail: "Tenta de novo.", retry: true };
  const links = (error.problem as { externalLinks?: ExternalLinks } | undefined)?.externalLinks;
  return { ...problemBase(error), ...(links ? { links } : {}) };
}

function problemBase(error: ApiError): Problem {
  switch (error.code) {
    case "STATION_NOT_FOUND":
      return { title: "Posto não encontrado", detail: "Ele pode ter saído do ar.", retry: false };
    case "ORIGIN_NOT_ROUTABLE":
      return {
        title: "Sua posição está fora do mapa",
        detail: "A rota só funciona no Maranhão. No computador, a localização às vezes vem errada.",
        retry: false,
        fallback: true,
      };
    case "DESTINATION_NOT_ROUTABLE":
    case "ROUTE_NOT_FOUND":
      return { title: "Não achei caminho de carro", detail: "Tente partir de outro ponto.", retry: false };
    case "ROUTING_UNAVAILABLE":
    case "ROUTING_TIMEOUT":
      return { title: "Rota demorando", detail: "Mantive a última rota e já estou tentando de novo.", retry: true };
  }
  if (error.status === 0) return { title: "Sem conexão", detail: "Confere a internet ou se o backend tá rodando.", retry: true };
  return { title: "Não deu pra calcular a rota", detail: "Tenta de novo daqui a pouco.", retry: true };
}
