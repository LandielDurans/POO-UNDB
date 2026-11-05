import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";

// Junta classes do Tailwind e resolve conflitos (ex.: "p-2" + "p-4" vira só "p-4"). Padrão do shadcn.
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}
