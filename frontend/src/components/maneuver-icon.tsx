import {
  ArrowUp,
  ArrowUpLeft,
  ArrowUpRight,
  CornerUpLeft,
  CornerUpRight,
  Flag,
  RefreshCw,
  Ship,
  Undo2,
  type LucideIcon,
} from "lucide-react";
import type { Maneuver } from "@/types/navigation";

const icons: Record<Maneuver, LucideIcon> = {
  CONTINUE: ArrowUp,
  TURN_SLIGHT_LEFT: ArrowUpLeft,
  TURN_LEFT: CornerUpLeft,
  TURN_SHARP_LEFT: CornerUpLeft,
  TURN_SLIGHT_RIGHT: ArrowUpRight,
  TURN_RIGHT: CornerUpRight,
  TURN_SHARP_RIGHT: CornerUpRight,
  KEEP_LEFT: ArrowUpLeft,
  KEEP_RIGHT: ArrowUpRight,
  U_TURN: Undo2,
  U_TURN_LEFT: Undo2,
  U_TURN_RIGHT: Undo2,
  ENTER_ROUNDABOUT: RefreshCw,
  LEAVE_ROUNDABOUT: ArrowUpRight,
  FERRY: Ship,
  VIA_REACHED: Flag,
  ARRIVE: Flag,
  UNKNOWN: ArrowUp,
};

export function ManeuverIcon({ maneuver, className }: { maneuver: Maneuver; className?: string }) {
  const Icon = icons[maneuver];
  return <Icon aria-hidden="true" className={className} />;
}
