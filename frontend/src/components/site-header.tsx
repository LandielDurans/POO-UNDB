import Link from "next/link";
import { AccountLink } from "@/components/account-link";
import { Logo } from "@/components/logo";

const navLink =
  "rounded-full px-3 py-2 text-sm font-semibold text-ink transition-colors hover:bg-sunk focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand sm:px-4";

// Cabeçalho das páginas abertas (home, postos, ranking).
export function SiteHeader() {
  return (
    <header className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-2 px-4 pt-6">
      <Logo />
      <nav className="flex items-center gap-1">
        <Link href="/mapa" className={navLink}>Mapa</Link>
        <Link href="/postos" className={navLink}>Postos</Link>
        <Link href="/ranking" className={navLink}>Ranking</Link>
        <AccountLink />
      </nav>
    </header>
  );
}
