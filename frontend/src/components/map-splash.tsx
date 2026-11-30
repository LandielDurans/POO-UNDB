"use client";

import { useEffect, useState } from "react";
import { LogoMark, Wordmark } from "@/components/logo-mark";

// Intro rápida da tela inicial, como a abertura de um app: logo, nome e um carrinho andando na
// estrada tracejada. Some sozinha em ~1,8 s (o CSS já esconde, mesmo antes do JavaScript carregar)
// e com um toque. Quem prefere menos movimento não vê.
export function MapSplash() {
  const [show, setShow] = useState(true);

  useEffect(() => {
    const timer = setTimeout(() => setShow(false), 1900);
    return () => clearTimeout(timer);
  }, []);

  if (!show) return null;

  return (
    <div
      aria-hidden="true"
      onClick={() => setShow(false)}
      className="map-splash brand-glow fixed inset-0 z-[2000] flex flex-col items-center justify-center gap-4 text-on-brand"
    >
      <LogoMark className="map-splash-logo h-28 w-28 drop-shadow-[0_18px_24px_oklch(0.2_0.05_165/0.45)]" />
      <Wordmark className="text-[42px] leading-none" />
      <p className="text-lg font-medium text-on-brand/85">Bora economizar?</p>
      <span className="map-splash-road relative mt-8 block h-0 w-44">
        <svg viewBox="0 0 44 24" className="map-splash-car absolute -top-[9px] h-[17px] w-8 -translate-x-1/2" aria-hidden="true">
          <rect x="1" y="2" width="42" height="20" rx="8" fill="#fff" />
          <path d="M28 5.5h4.5c2.6 0 4.5 2.9 4.5 6.5s-1.9 6.5-4.5 6.5H28c.9-2 1.4-4.2 1.4-6.5S28.9 7.5 28 5.5Z" fill="#14161B" />
          <rect x="14" y="6.5" width="12" height="11" rx="3" fill="#F2ECE1" />
        </svg>
      </span>
    </div>
  );
}
