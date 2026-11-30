import { MapSplash } from "@/components/map-splash";
import { StationsMapView } from "@/components/stations-map-view";

// Tela inicial = o mapa, como no Google Maps: abriu o app, já vê os postos ao redor com o
// preço de hoje e vai até um deles com a navegação em tempo real.
export default function HomePage() {
  return (
    <>
      <StationsMapView />
      <MapSplash />
    </>
  );
}
