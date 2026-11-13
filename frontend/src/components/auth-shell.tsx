import Link from "next/link";
import { LogoMark } from "@/components/logo-mark";

// Moldura das telas de conta (entrar e criar conta): logo no topo
// e o formulário centralizado, nas cores do tema do app.
export function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string;
  subtitle: string;
  children: React.ReactNode;
}) {
  return (
    <div className="flex min-h-screen flex-col items-center bg-canvas px-4 py-10 sm:py-16">
      <Link
        href="/"
        aria-label="FuelFinder, página inicial"
        className="flex flex-col items-center gap-2 rounded-3xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
      >
        <LogoMark className="h-24 w-24" />
        <span className="text-3xl font-extrabold tracking-tight text-ink">
          Fuel<span className="text-brand">Finder</span>
        </span>
      </Link>

      <main className="mt-10 w-full max-w-sm">
        <h1 className="text-center text-2xl font-bold tracking-tight text-ink">{title}</h1>
        <p className="mt-2 text-center text-sm text-muted">{subtitle}</p>
        <div className="mt-8">{children}</div>
      </main>
    </div>
  );
}
