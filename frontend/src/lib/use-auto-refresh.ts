"use client";

import { useEffect, useRef } from "react";

const INTERVAL_MS = 2 * 60 * 1000;

// O backend calcula "aberto/fechado" na hora da busca. Se a tela ficar parada,
// esse status envelhece. Então buscamos de novo a cada 2 min e quando a pessoa volta pra aba.
export function useAutoRefresh(refresh: () => void) {
  const latest = useRef(refresh);
  latest.current = refresh;

  useEffect(() => {
    const run = () => {
      if (document.visibilityState === "visible") latest.current();
    };
    const timer = setInterval(run, INTERVAL_MS);
    document.addEventListener("visibilitychange", run);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", run);
    };
  }, []);
}
