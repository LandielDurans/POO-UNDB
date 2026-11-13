import { useId } from "react";

// Símbolo da marca: placa de vidro clara (cantos arredondados) com o pin verde,
// o bico da bomba e a gota amarela. Versão para o tema claro do app, sem fundo escuro.
// SVG pra ficar nítido em qualquer tamanho.
export function LogoMark({ className = "" }: { className?: string }) {
  const id = useId();
  const vidro = `${id}-vidro`;
  const brilho = `${id}-brilho`;
  const verde = `${id}-verde`;
  const sombra = `${id}-sombra`;

  return (
    <svg viewBox="0 0 80 80" aria-hidden="true" className={className}>
      <defs>
        <linearGradient id={vidro} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="oklch(1 0 0)" />
          <stop offset="1" stopColor="oklch(0.93 0.035 160)" />
        </linearGradient>
        <linearGradient id={brilho} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="oklch(1 0 0)" stopOpacity="0.9" />
          <stop offset="1" stopColor="oklch(1 0 0)" stopOpacity="0" />
        </linearGradient>
        <linearGradient id={verde} x1="0.2" y1="0" x2="0.8" y2="1">
          <stop offset="0" stopColor="oklch(0.66 0.14 158)" />
          <stop offset="1" stopColor="oklch(0.45 0.11 162)" />
        </linearGradient>
        <filter id={sombra} x="-20%" y="-20%" width="140%" height="150%">
          <feDropShadow dx="0" dy="3" stdDeviation="3" floodColor="oklch(0.35 0.06 165)" floodOpacity="0.25" />
        </filter>
      </defs>

      {/* placa de vidro */}
      <rect x="4" y="3" width="72" height="72" rx="20" fill={`url(#${vidro})`} filter={`url(#${sombra})`} />
      <rect x="4.75" y="3.75" width="70.5" height="70.5" rx="19.25" fill="none" stroke="oklch(0.85 0.04 160)" strokeWidth="1.5" />
      <path d="M10 22C10 13 15 9 24 9h32c9 0 14 4 14 13v3C52 18 28 18 10 27Z" fill={`url(#${brilho})`} />

      {/* pin */}
      <path
        d="M37 14c-11.6 0-20.5 8.9-20.5 20.4 0 13.6 15.4 27.4 19.1 34.4a1.6 1.6 0 0 0 2.8 0c3.7-7 19.1-20.8 19.1-34.4C57.5 22.9 48.6 14 37 14Z"
        fill={`url(#${verde})`}
      />
      <circle cx="37" cy="34.4" r="12.2" fill="oklch(0.99 0.005 95)" />

      {/* bico da bomba */}
      <path
        d="M28 44.5l5.3-9.4c.5-.8 1.3-1.3 2.2-1.3h7l2.9 3.6-4.6 1-1.4 2.5-3.2-1.2-3.7 6.9Z"
        fill="oklch(0.3 0.06 165)"
      />
      <path d="M42.2 33.8l7-3.8 1.6 3-6.7 3.6Z" fill="oklch(0.3 0.06 165)" />

      {/* gota */}
      <path d="M60 33c-2.2 3-3.9 5.4-3.9 7.2a3.9 3.9 0 0 0 7.8 0c0-1.8-1.7-4.2-3.9-7.2Z" fill="oklch(0.8 0.16 85)" />
    </svg>
  );
}
