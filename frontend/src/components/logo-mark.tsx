// Símbolo da marca: a placa verde com o pin, o bico da bomba e a gota (public/logo-icone.png,
// recortada da logo oficial com fundo transparente).
/* eslint-disable @next/next/no-img-element */
export function LogoMark({ className = "" }: { className?: string }) {
  return <img src="/logo-icone.png" alt="" aria-hidden="true" draggable={false} className={`select-none object-contain ${className}`} />;
}

// Nome da marca no estilo da logo: "Fuel" branco e "Finder" amarelo, com contorno escuro.
export function Wordmark({ className = "" }: { className?: string }) {
  const stroke = { WebkitTextStroke: "0.14em oklch(0.2 0.04 165)", paintOrder: "stroke fill" } as const;
  return (
    <span className={`font-extrabold tracking-tight ${className}`}>
      <span style={stroke} className="text-[oklch(0.98_0.003_95)]">Fuel</span>
      <span style={stroke} className="text-[oklch(0.84_0.17_88)]">Finder</span>
    </span>
  );
}
