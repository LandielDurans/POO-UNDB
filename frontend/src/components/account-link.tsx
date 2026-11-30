"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { getSession } from "@/lib/session";

// "Entrar" para visitante, "Minha conta" para quem já está logado.
export function AccountLink() {
  const [logged, setLogged] = useState(false);
  useEffect(() => setLogged(Boolean(getSession())), []);

  return (
    <Link
      href={logged ? "/conta" : "/login"}
      className="rounded-full px-3 py-2 text-sm font-semibold text-brand-strong transition-colors hover:bg-brand-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand sm:px-4"
    >
      {logged ? "Minha conta" : "Entrar"}
    </Link>
  );
}
