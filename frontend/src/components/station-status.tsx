import { statusLabel } from "@/lib/station-format";
import type { OperatingStatus } from "@/types/station";

// Bolinha + texto: a cor ajuda, mas o texto é o que informa.
export function StationStatus({ status }: { status: OperatingStatus }) {
  const open = status === "OPEN";
  return (
    <span
      className={`inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-semibold ${
        open ? "bg-brand-soft text-brand-strong" : "bg-sunk text-muted"
      }`}
    >
      <span
        aria-hidden="true"
        className={`h-2 w-2 rounded-full ${open ? "bg-success" : status === "CLOSED" ? "bg-muted" : "bg-danger"}`}
      />
      {statusLabel[status]}
    </span>
  );
}
