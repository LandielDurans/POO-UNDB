"use client";

import { Mic } from "lucide-react";
import { useEffect, useState } from "react";
import { cn } from "@/lib/utils";

// Baseado no componente AIVoiceInput (shadcn). Mudanças: ele era só visual (contava o tempo),
// aqui ele é controlado de fora (listening), então mostra o estado real do microfone.
// Também troquei preto/branco pelas cores do tema e os textos pra português.
interface AIVoiceInputProps {
  listening: boolean;
  onToggle: () => void;
  visualizerBars?: number;
  className?: string;
}

export function AIVoiceInput({ listening, onToggle, visualizerBars = 32, className }: AIVoiceInputProps) {
  const [time, setTime] = useState(0);
  const [heights, setHeights] = useState<number[]>([]);

  useEffect(() => {
    if (!listening) {
      setTime(0);
      return;
    }
    const timer = setInterval(() => setTime((t) => t + 1), 1000);
    return () => clearInterval(timer);
  }, [listening]);

  // Alturas sorteadas no cliente (no servidor daria diferença de HTML na hidratação).
  useEffect(() => {
    if (!listening) return;
    const shuffle = () => setHeights(Array.from({ length: visualizerBars }, () => 20 + Math.random() * 80));
    shuffle();
    const timer = setInterval(shuffle, 300);
    return () => clearInterval(timer);
  }, [listening, visualizerBars]);

  const mm = String(Math.floor(time / 60)).padStart(2, "0");
  const ss = String(time % 60).padStart(2, "0");

  return (
    <div className={cn("w-full py-2", className)}>
      <div className="mx-auto flex w-full max-w-xl flex-col items-center gap-2">
        <button
          type="button"
          onClick={onToggle}
          aria-label={listening ? "Parar de ouvir" : "Buscar por voz"}
          aria-pressed={listening}
          className={cn(
            "grid h-16 w-16 place-items-center rounded-2xl transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand",
            listening ? "bg-brand-soft" : "hover:bg-sunk",
          )}
        >
          {listening ? (
            <span className="h-6 w-6 animate-spin rounded-sm bg-brand" style={{ animationDuration: "3s" }} />
          ) : (
            <Mic className="h-6 w-6 text-brand-strong" />
          )}
        </button>

        <span className={cn("text-sm tabular-nums transition-opacity", listening ? "text-ink" : "text-muted/60")}>
          {mm}:{ss}
        </span>

        <div className="flex h-4 w-64 items-center justify-center gap-0.5" aria-hidden="true">
          {Array.from({ length: visualizerBars }, (_, i) => (
            <span
              key={i}
              className={cn(
                "w-0.5 rounded-full transition-all duration-300",
                listening ? "bg-brand" : "h-1 bg-line",
              )}
              style={listening ? { height: `${heights[i] ?? 20}%` } : undefined}
            />
          ))}
        </div>

        <p role="status" className="h-4 text-xs text-muted">
          {listening ? "Pode falar, tô ouvindo..." : "Toque pra falar"}
        </p>
      </div>
    </div>
  );
}
