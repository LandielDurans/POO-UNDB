import { useId } from "react";

// Símbolo da marca: pin de mapa com um "F" e o bico da bomba de combustível,
// em cima de um anel amarelo (o ponto no mapa). Feito em SVG pra ficar nítido em qualquer tamanho.
export function LogoMark({ className = "" }: { className?: string }) {
  const id = useId();
  const verde = `${id}-verde`;

  return (
    <svg viewBox="0 0 64 72" aria-hidden="true" className={className}>
      <defs>
        <radialGradient id={verde} cx="0.4" cy="0.35" r="0.7">
          <stop offset="0" stopColor="oklch(0.56 0.13 155)" />
          <stop offset="1" stopColor="oklch(0.4 0.1 160)" />
        </radialGradient>
      </defs>

      {/* anel amarelo no chão */}
      <ellipse cx="32" cy="64" rx="17" ry="5" fill="none" strokeWidth="3.5" className="stroke-lane" />

      {/* pin */}
      <path
        d="M32 2C17.6 2 7 12.6 7 26.4c0 15.4 17.2 30.6 23.3 37.2a2.3 2.3 0 0 0 3.4 0C39.8 57 57 41.8 57 26.4 57 12.6 46.4 2 32 2Z"
        fill="oklch(0.99 0.01 95)"
        stroke="oklch(0.22 0.03 165)"
        strokeWidth="2.2"
      />
      <circle cx="32" cy="26" r="18" fill={`url(#${verde})`} stroke="oklch(0.22 0.03 165)" strokeWidth="1.6" />

      {/* curva amarela embaixo do F */}
      <path d="M21 36c6 4.5 14 4 20-2" fill="none" strokeWidth="3" strokeLinecap="round" className="stroke-lane" />

      {/* F inclinado */}
      <path
        d="M24.5 13.5h15.2l-1.4 5.2h-9.6l-.9 3.4h8.4l-1.4 5.1h-8.4l-2.2 8.3h-5.6l5.9-22Z"
        fill="oklch(0.99 0.01 95)"
        stroke="oklch(0.22 0.03 165)"
        strokeWidth="1.2"
        strokeLinejoin="round"
      />

      {/* bico da bomba */}
      <path
        d="M39 23.5l3.2-2.3 4.6 6.3-2 1.5 1.6 5.6-3.4 1-1.8-5.9-1.4 1-3.2-4.4Z"
        strokeWidth="1.2"
        strokeLinejoin="round"
        stroke="oklch(0.22 0.03 165)"
        className="fill-lane"
      />
    </svg>
  );
}
