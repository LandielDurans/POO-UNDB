import type { Metadata } from "next";
import { SiteHeader } from "@/components/site-header";
import { StationDetails } from "./station-details";

export const metadata: Metadata = { title: "Posto · FuelFinder" };

export default function PostoPage({ params }: { params: { id: string } }) {
  return (
    <div className="min-h-screen">
      <SiteHeader />
      <main className="mx-auto max-w-3xl px-4 pb-16 pt-8">
        <StationDetails id={params.id} />
      </main>
    </div>
  );
}
