import Link from "next/link";
import { LogoMark, Wordmark } from "@/components/logo-mark";

// Logo completa: símbolo + nome, como na logo oficial.
export function Logo() {
  return (
    <Link
      href="/"
      aria-label="FuelFinder, página inicial"
      className="inline-flex items-center gap-2 rounded-full focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand"
    >
      <LogoMark className="h-10 w-10" />
      <Wordmark className="text-xl" />
    </Link>
  );
}
