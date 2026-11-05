import { useId } from "react";

// Ilustração genérica de posto, enquanto não temos foto de verdade de cada um.
// A cor da cobertura muda conforme a bandeira, então os cartões não ficam todos iguais.
const PALETTE = [
  { roof: "oklch(0.52 0.1 165)", stripe: "oklch(0.88 0.14 95)" },
  { roof: "oklch(0.55 0.15 25)", stripe: "oklch(0.92 0.1 90)" },
  { roof: "oklch(0.5 0.12 250)", stripe: "oklch(0.88 0.14 95)" },
  { roof: "oklch(0.62 0.15 60)", stripe: "oklch(0.97 0.02 95)" },
];

function pick(seed: string) {
  let hash = 0;
  for (const char of seed) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return PALETTE[hash % PALETTE.length];
}

export function StationCover({ seed, className = "" }: { seed: string; className?: string }) {
  const id = useId();
  const sky = `${id}-sky`;
  const { roof, stripe } = pick(seed);

  return (
    <svg viewBox="0 0 320 180" aria-hidden="true" preserveAspectRatio="xMidYMid slice" className={className}>
      <defs>
        <linearGradient id={sky} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="oklch(0.9 0.05 220)" />
          <stop offset="1" stopColor="oklch(0.97 0.02 95)" />
        </linearGradient>
      </defs>
      <rect width="320" height="180" fill={`url(#${sky})`} />
      {/* chão */}
      <rect y="140" width="320" height="40" fill="oklch(0.8 0.01 95)" />
      <rect y="156" width="320" height="4" fill="oklch(0.92 0.01 95)" />
      {/* cobertura */}
      <rect x="40" y="40" width="240" height="26" rx="4" fill={roof} />
      <rect x="40" y="60" width="240" height="6" fill={stripe} />
      <rect x="70" y="66" width="8" height="74" fill="oklch(0.85 0.01 95)" />
      <rect x="242" y="66" width="8" height="74" fill="oklch(0.85 0.01 95)" />
      {/* bombas */}
      {[118, 182].map((x) => (
        <g key={x}>
          <rect x={x} y="92" width="22" height="48" rx="3" fill="oklch(0.97 0.01 95)" />
          <rect x={x + 4} y="98" width="14" height="10" rx="1.5" fill={roof} />
          <rect x={x} y="132" width="22" height="8" fill={roof} />
          <path d={`M${x + 22} 104 q10 2 8 18`} fill="none" stroke="oklch(0.3 0.02 165)" strokeWidth="2.5" />
        </g>
      ))}
      {/* placa de preço */}
      <rect x="282" y="78" width="26" height="40" rx="3" fill={roof} />
      <rect x="286" y="84" width="18" height="6" rx="1" fill={stripe} />
      <rect x="286" y="94" width="18" height="6" rx="1" fill={stripe} />
      <rect x="286" y="104" width="18" height="6" rx="1" fill={stripe} />
      <rect x="293" y="118" width="4" height="22" fill="oklch(0.6 0.01 95)" />
    </svg>
  );
}
