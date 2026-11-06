import type { Metadata } from "next";
import { Suspense } from "react";
import { SiteHeader } from "@/components/site-header";
import { StationSearch } from "./station-search";

export const metadata: Metadata = { title: "Postos · FuelFinder" };

export default function PostosPage() {
  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <h1 className="text-3xl font-bold tracking-tight text-ink sm:text-4xl">Buscar postos</h1>
        <p className="mt-2 text-muted">Procure pelo nome do posto, pela rua ou pela cidade.</p>
        {/* Suspense é exigido pelo Next porque a busca lê o ?q= da URL */}
        <Suspense fallback={null}>
          <StationSearch />
        </Suspense>
      </main>
    </div>
  );
}
