"use client";

import "leaflet/dist/leaflet.css";
import { useEffect } from "react";
import { CircleMarker, MapContainer, Polyline, TileLayer, useMap } from "react-leaflet";
import type { LatLng, RouteResponse } from "@/types/navigation";

// Mapa do OpenStreetMap com o traçado da rota. Leaflet mexe direto no DOM,
// por isso esse componente é carregado só no navegador (dynamic import com ssr: false).
interface Props {
  route: RouteResponse;
  position: LatLng | null;
  follow: boolean;
}

export default function RouteMap({ route, position, follow }: Props) {
  // GeoJSON vem [lng, lat]; o Leaflet usa [lat, lng]
  const line = route.geometry.coordinates.map(([lng, lat]) => [lat, lng] as [number, number]);
  const station = route.station.location;

  return (
    <MapContainer
      center={line[0]}
      zoom={15}
      zoomControl={false}
      className="h-full w-full"
      attributionControl
    >
      <TileLayer
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> · GraphHopper'
        maxZoom={19}
      />
      {/* contorno escuro por baixo deixa a linha legível em cima de qualquer rua */}
      <Polyline positions={line} pathOptions={{ color: "#0b3d2c", weight: 10, opacity: 0.5 }} />
      <Polyline positions={line} pathOptions={{ color: "#1f9d6b", weight: 6 }} />
      <CircleMarker
        center={[station.latitude, station.longitude]}
        radius={10}
        pathOptions={{ color: "#0b3d2c", fillColor: "#f2c94c", fillOpacity: 1, weight: 3 }}
      />
      {position ? (
        <CircleMarker
          center={[position.latitude, position.longitude]}
          radius={9}
          pathOptions={{ color: "#ffffff", fillColor: "#2563eb", fillOpacity: 1, weight: 3 }}
        />
      ) : null}
      <Camera route={route} position={position} follow={follow} />
    </MapContainer>
  );
}

function Camera({ route, position, follow }: Props) {
  const map = useMap();

  // Ao receber uma rota nova, enquadra o caminho todo.
  useEffect(() => {
    const [minLng, minLat, maxLng, maxLat] = route.bbox;
    map.fitBounds(
      [
        [minLat, minLng],
        [maxLat, maxLng],
      ],
      { padding: [40, 40] },
    );
  }, [map, route]);

  // No modo "seguir", a câmera acompanha a pessoa, como no Waze.
  useEffect(() => {
    if (follow && position) map.setView([position.latitude, position.longitude], 17, { animate: true });
  }, [map, follow, position]);

  return null;
}
