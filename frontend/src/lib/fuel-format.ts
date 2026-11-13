import type { FuelType } from "@/types/fuel";

export const fuelLabel: Record<FuelType, string> = {
  REGULAR_GASOLINE: "Gasolina comum",
  PREMIUM_GASOLINE: "Gasolina aditivada",
  ETHANOL: "Etanol",
  DIESEL: "Diesel",
  DIESEL_S10: "Diesel S10",
};

// Preço com 3 casas, igual ao da bomba (R$ 5,899).
const price = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  minimumFractionDigits: 3,
  maximumFractionDigits: 3,
});

export function formatPrice(value: number) {
  return price.format(value);
}

export function formatUpdatedAt(iso: string) {
  const days = Math.floor((Date.now() - new Date(iso).getTime()) / 86_400_000);
  if (days <= 0) return "atualizado hoje";
  if (days === 1) return "atualizado ontem";
  return `atualizado há ${days} dias`;
}
