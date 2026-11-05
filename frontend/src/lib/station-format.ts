import type { OpeningHours, OperatingStatus } from "@/types/station";

export const statusLabel: Record<OperatingStatus, string> = {
  OPEN: "Aberto agora",
  CLOSED: "Fechado agora",
  TEMPORARILY_CLOSED: "Fechado por ora",
};

export function formatHours(hours: OpeningHours) {
  if (hours.alwaysOpen) return "24 horas";
  return `${hours.opensAt} às ${hours.closesAt}`;
}
