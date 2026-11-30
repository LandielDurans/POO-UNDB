import type { ExternalLinks } from "@/types/navigation";

// Só abre links https do Google Maps ou do Waze (vêm do backend em ExternalNavigationLinks).
function safe(url: string | undefined, host: RegExp) {
  try {
    const u = new URL(url ?? "");
    return u.protocol === "https:" && host.test(u.hostname) ? u.toString() : null;
  } catch {
    return null;
  }
}

// Alternativa discreta: a navegação principal continua no próprio site.
export function ExternalNavLinks({ links, className = "" }: { links?: ExternalLinks | null; className?: string }) {
  const maps = safe(links?.googleMaps, /(^|\.)google\.com$/);
  const waze = safe(links?.waze, /(^|\.)waze\.com$/);
  if (!maps && !waze) return null;
  return (
    <p className={`text-center text-xs text-muted ${className}`}>
      Prefere outro app? Abrir no{" "}
      {maps ? <a href={maps} target="_blank" rel="noopener noreferrer" className="font-semibold text-brand-strong underline">Google Maps</a> : null}
      {maps && waze ? " · " : null}
      {waze ? <a href={waze} target="_blank" rel="noopener noreferrer" className="font-semibold text-brand-strong underline">Waze</a> : null}
    </p>
  );
}
