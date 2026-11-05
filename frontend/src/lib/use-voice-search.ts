"use client";

import { useEffect, useRef, useState } from "react";

// A Web Speech API não vem nos tipos padrão do TypeScript, então declaramos só o que usamos.
interface Recognition {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  start(): void;
  stop(): void;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
}

type RecognitionConstructor = new () => Recognition;

function getRecognition(): RecognitionConstructor | undefined {
  const w = window as unknown as {
    SpeechRecognition?: RecognitionConstructor;
    webkitSpeechRecognition?: RecognitionConstructor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition;
}

// Busca por voz com o reconhecimento do próprio navegador (Chrome, Edge, Safari).
// Funciona sem biblioteca e sem chave de API. No Firefox não existe, então o botão nem aparece.
export function useVoiceSearch(onText: (text: string) => void) {
  const [supported, setSupported] = useState(false);
  const [listening, setListening] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const recognition = useRef<Recognition | null>(null);

  useEffect(() => {
    setSupported(Boolean(getRecognition()));
    return () => recognition.current?.stop();
  }, []);

  function start() {
    const Ctor = getRecognition();
    if (!Ctor || listening) return;

    const rec = new Ctor();
    rec.lang = "pt-BR";
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (event) => {
      const text = event.results[0]?.[0]?.transcript ?? "";
      if (text) onText(text.replace(/[.!?]$/, ""));
    };
    rec.onerror = (event) => {
      setError(
        event.error === "not-allowed"
          ? "Libera o microfone no navegador pra buscar por voz."
          : event.error === "no-speech"
            ? "Não ouvi nada. Tenta de novo."
            : "Não deu pra usar o microfone agora.",
      );
    };
    rec.onend = () => setListening(false);

    recognition.current = rec;
    setError(null);
    setListening(true);
    rec.start();
  }

  function stop() {
    recognition.current?.stop();
  }

  return { supported, listening, error, start, stop };
}
