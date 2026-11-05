import Link from "next/link";
import { Logo } from "@/components/logo";

// Cabeçalho simples das páginas abertas (home, postos).
export function SiteHeader() {
  return (
    <header className="mx-auto flex max-w-5xl items-center justify-between px-4 pt-6">
      <Logo />
      <nav className="flex items-center gap-1">
        <Link
          href="/postos"
          className="rounded-full px-4 py-2 text-sm font-semibold text-ink transition-colors hover:bg-sunk focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
        >
          Postos
        </Link>
        <Link
          href="/login"
          className="rounded-full px-4 py-2 text-sm font-semibold text-brand-strong transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
        >
          Entrar
        </Link>
      </nav>
    </header>
  );
}
