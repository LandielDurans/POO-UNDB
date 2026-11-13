"use client";

import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { ArrowLeft, Crosshair, List, Volume2, VolumeX } from "lucide-react";
import { ManeuverIcon } from "@/components/maneuver-icon";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import {
  calculateRoute,
  distanceMeters,
  formatDistance,
  formatDuration,
  nearestPoint,
} from "@/lib/navigation";
import { getSession } from "@/lib/session";
import type { LatLng, RouteResponse } from "@/types/navigation";

const RouteMap = dynamic(() => import("@/components/route-map"), {
  ssr: false,
  loading: () => <div className="h-full w-full animate-pulse bg-sunk" />,
});

// Regras sugeridas pelo backend (navigation-guide.md, seção 3):
const OFF_ROUTE_METERS = 50; // saiu da rota se ficar a mais de 50 m do traçado...
const OFF_ROUTE_READINGS = 2; // ...em duas leituras seguidas do GPS
const MIN_RECALC_MS = 10_000; // e no mínimo 10 s entre um recálculo e outro
const ARRIVED_METERS = 30;

type Problem = { title: string; detail: string; retry: boolean };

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
    const canRetry = !problem || (problem.retry && Date.now() - lastCalc.current >= 30_000);
    if (canRetry) recalculate(position);
  }, [position, route, problem, recalculate]);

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
    if (distanceMeters(position, station) <= ARRIVED_METERS) {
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
          <Waiting gpsError={gpsError} problem={problem} stationId={stationId} />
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

          <div className="mt-4 grid grid-cols-2 gap-2 text-sm font-semibold">
            <a href={route.externalLinks.waze} target="_blank" rel="noopener noreferrer" className="rounded-full py-3 text-center ring-1 ring-line">
              Abrir no Waze
            </a>
            <a href={route.externalLinks.googleMaps} target="_blank" rel="noopener noreferrer" className="rounded-full py-3 text-center ring-1 ring-line">
              Google Maps
            </a>
          </div>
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

function Waiting({ gpsError, problem, stationId }: { gpsError: string | null; problem: Problem | null; stationId: string }) {
  const message = gpsError ?? (problem ? `${problem.title}. ${problem.detail}` : null);
  return (
    <div className="grid h-full place-items-center p-6 text-center">
      <div className="max-w-xs">
        {message ? (
          <>
            <p className="font-semibold text-ink">{message}</p>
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
  switch (error.code) {
    case "STATION_NOT_FOUND":
      return { title: "Posto não encontrado", detail: "Ele pode ter saído do ar.", retry: false };
    case "ORIGIN_NOT_ROUTABLE":
      return { title: "Sua posição está fora do mapa", detail: "A rota só funciona no Maranhão por enquanto.", retry: false };
    case "DESTINATION_NOT_ROUTABLE":
    case "ROUTE_NOT_FOUND":
      return { title: "Não achei caminho de carro", detail: "Tenta abrir no Waze ou no Google Maps.", retry: false };
    case "ROUTING_UNAVAILABLE":
    case "ROUTING_TIMEOUT":
      return { title: "Rota indisponível agora", detail: "Mantive a última rota. Tenta de novo em 30 s.", retry: true };
  }
  if (error.status === 0) return { title: "Sem conexão", detail: "Confere a internet ou se o backend tá rodando.", retry: true };
  return { title: "Não deu pra calcular a rota", detail: "Tenta de novo daqui a pouco.", retry: true };
}
