"use client";

import "leaflet/dist/leaflet.css";
import L from "leaflet";
import { useEffect, useMemo, useRef } from "react";
import { CircleMarker, MapContainer, Marker, TileLayer, useMap, useMapEvents } from "react-leaflet";
import { formatPrice } from "@/lib/fuel-format";
import type { LatLng } from "@/types/navigation";
import type { Station } from "@/types/station";

// Mapa do OpenStreetMap com um pin por posto, mostrando o preço do combustível escolhido.
// Leaflet mexe direto no DOM, por isso a página carrega este componente só no navegador.

export interface MapPoint {
  station: Station;
  /** Preço do combustível escolhido; null quando o posto não tem esse combustível agora. */
  price: number | null;
}

interface Props {
  points: MapPoint[];
  position: LatLng | null;
  selectedId: string | null;
  cheapestId: string | null;
  onSelect: (id: string | null) => void;
  /** Muda quando a página pede para enquadrar tudo de novo (botão "ver todos"). */
  fitKey: number;
  /** Muda quando a página pede para centralizar na pessoa (botão de localização). */
  locateKey: number;
}

// Fallback do mapa quando ainda não há posto nem posição: centro de São Luís.
const SAO_LUIS: [number, number] = [-2.5307, -44.3068];

function pinIcon(point: MapPoint, selected: boolean, cheapest: boolean) {
  const closed = point.station.operatingStatus !== "OPEN";
  const label = closed ? "Fechado" : point.price != null ? formatPrice(point.price) : "Sem preço";
  const classes = ["ff-pin", selected && "ff-pin-on", cheapest && !closed && "ff-pin-cheap", (closed || point.price == null) && "ff-pin-off"]
    .filter(Boolean)
    .join(" ");
  return L.divIcon({
    className: "ff-pin-wrap",
    html: `<span class="${classes}">${label}</span>`,
    iconSize: [86, 44],
    iconAnchor: [43, 44],
  });
}

export default function StationsMap({ points, position, selectedId, cheapestId, onSelect, fitKey, locateKey }: Props) {
  return (
    <MapContainer center={SAO_LUIS} zoom={13} zoomControl={false} className="h-full w-full" attributionControl>
      <TileLayer
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        maxZoom={19}
      />
      {points.map((point) => (
        <StationPin
          key={point.station.id}
          point={point}
          selected={point.station.id === selectedId}
          cheapest={point.station.id === cheapestId}
          onSelect={onSelect}
        />
      ))}
      {position ? (
        <>
          <CircleMarker
            center={[position.latitude, position.longitude]}
            radius={18}
            pathOptions={{ stroke: false, fillColor: "#2563eb", fillOpacity: 0.15 }}
          />
          <CircleMarker
            center={[position.latitude, position.longitude]}
            radius={8}
            pathOptions={{ color: "#ffffff", fillColor: "#2563eb", fillOpacity: 1, weight: 3 }}
          />
        </>
      ) : null}
      <Camera points={points} position={position} selectedId={selectedId} fitKey={fitKey} locateKey={locateKey} />
      <EmptyClick onSelect={onSelect} />
    </MapContainer>
  );
}

function StationPin({ point, selected, cheapest, onSelect }: { point: MapPoint; selected: boolean; cheapest: boolean; onSelect: (id: string) => void }) {
  const icon = useMemo(() => pinIcon(point, selected, cheapest), [point, selected, cheapest]);
  const { latitude, longitude } = point.station.location;
  return (
    <Marker
      position={[latitude, longitude]}
      icon={icon}
      zIndexOffset={selected ? 1000 : cheapest ? 500 : 0}
      title={point.station.name}
      keyboard
      eventHandlers={{ click: () => onSelect(point.station.id) }}
    />
  );
}

// Tocar no mapa fora de um pin fecha o posto selecionado
function EmptyClick({ onSelect }: { onSelect: (id: string | null) => void }) {
  useMapEvents({ click: () => onSelect(null) });
  return null;
}

function Camera({ points, position, selectedId, fitKey, locateKey }: Pick<Props, "points" | "position" | "selectedId" | "fitKey" | "locateKey">) {
  const map = useMap();
  const fitted = useRef(-1);

  // Enquadra todos os postos (e a pessoa, se estiver por perto) quando carrega e quando pedirem
  useEffect(() => {
    if (!points.length || fitted.current === fitKey) return;
    fitted.current = fitKey;
    const coords: [number, number][] = points.map((p) => [p.station.location.latitude, p.station.location.longitude]);
    if (position) coords.push([position.latitude, position.longitude]);
    // Folga maior em cima (barra e combustíveis) e embaixo (folha do posto), para nenhum pin ficar escondido
    map.fitBounds(coords, { paddingTopLeft: [40, 150], paddingBottomRight: [40, 230], maxZoom: 15 });
  }, [map, points, position, fitKey]);

  // Botão de localização: centraliza na pessoa
  useEffect(() => {
    if (locateKey > 0 && position) map.setView([position.latitude, position.longitude], 15, { animate: true });
    // só reage ao clique, não a cada leitura do GPS
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map, locateKey]);

  // Posto escolhido: traz para o meio, um pouco acima por causa da folha de baixo
  useEffect(() => {
    const point = points.find((p) => p.station.id === selectedId);
    if (!point) return;
    const target = map.project([point.station.location.latitude, point.station.location.longitude], map.getZoom()).add([0, 90]);
    map.panTo(map.unproject(target, map.getZoom()), { animate: true });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map, selectedId]);

  return null;
}
