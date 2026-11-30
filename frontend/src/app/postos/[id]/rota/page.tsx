import type { Metadata } from "next";
import { Navigator } from "./navigator";

export const metadata: Metadata = { title: "Rota · FuelFinder" };

export default function RotaPage({ params }: { params: { id: string } }) {
  return <Navigator stationId={params.id} />;
}
