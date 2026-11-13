import type { Metadata } from "next";
import { SiteHeader } from "@/components/site-header";
import { ManagerPanel } from "./manager-panel";

export const metadata: Metadata = { title: "Meu posto · FuelFinder" };

export default function GerentePage() {
  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <ManagerPanel />
      </main>
    </div>
  );
}
