import type { Metadata } from "next";
import { StationsMapView } from "./stations-map-view";

export const metadata: Metadata = { title: "Mapa de postos · FuelFinder" };

// Mapa em tela cheia com todos os postos: o coração do app (achar o posto e ir até ele).
export default function MapaPage() {
  return <StationsMapView />;
}
