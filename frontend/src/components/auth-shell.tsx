import Link from "next/link";
import { LogoMark } from "@/components/logo-mark";

// Moldura das telas de conta: topo verde com a gota (igual à intro)
// e um painel claro que sobe por cima, com cara de app no celular.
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
    <div className="flex min-h-screen flex-col">
      <header className="brand-glow px-4 pb-16 pt-8 sm:pb-20 sm:pt-12">
        <Link
          href="/"
          aria-label="FuelFinder, página inicial"
          className="mx-auto flex w-fit flex-col items-center gap-3 rounded-3xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-lane"
        >
          <span className="rounded-full bg-canvas p-3 shadow-[0_12px_24px_-8px_oklch(0.2_0.05_165/0.5)]">
            <LogoMark className="h-12 w-12" />
          </span>
          <span className="text-2xl font-bold tracking-tight text-on-brand">
            Fuel<span className="text-lane">Finder</span>
          </span>
        </Link>
      </header>

      <main className="-mt-8 flex-1 rounded-t-[2rem] bg-canvas px-4 pb-12 pt-8 sm:mx-auto sm:mb-12 sm:w-full sm:max-w-md sm:flex-none sm:rounded-[2rem] sm:bg-surface sm:px-8 sm:shadow-[0_24px_48px_-24px_oklch(0.2_0.05_165/0.35)]">
        <div className="mx-auto max-w-md">
          <h1 className="text-3xl font-bold tracking-tight text-ink">{title}</h1>
          <p className="mt-2 text-base text-muted">{subtitle}</p>
          <div className="mt-8">{children}</div>
        </div>
      </main>
    </div>
  );
}
