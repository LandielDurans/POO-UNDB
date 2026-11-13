"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { addFavorite, listFavorites, removeFavorite } from "@/lib/review-api";
import { getSession } from "@/lib/session";

// Coração de favoritar. Sem login, leva pro login e volta pro posto.
export function FavoriteButton({ stationId }: { stationId: string }) {
  const router = useRouter();
  const [favorite, setFavorite] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!getSession()) return;
    listFavorites()
      .then((list) => setFavorite(list.some((f) => f.stationId === stationId)))
      .catch(() => {});
  }, [stationId]);

  async function toggle() {
    if (!getSession()) {
      router.push(`/login?next=${encodeURIComponent(`/postos/${stationId}`)}`);
      return;
    }
    setBusy(true);
    try {
      if (favorite) await removeFavorite(stationId);
      else await addFavorite(stationId);
      setFavorite(!favorite);
    } catch {
      // mantém o estado anterior
    }
    setBusy(false);
  }

  return (
    <button
      type="button"
      onClick={toggle}
      disabled={busy}
      aria-pressed={favorite}
      className={`inline-flex h-10 items-center gap-2 rounded-full px-4 text-sm font-semibold ring-1 transition-colors disabled:opacity-60 ${favorite ? "bg-danger/10 text-danger ring-danger/30" : "text-ink ring-line hover:bg-sunk"}`}
    >
      <span aria-hidden="true">{favorite ? "♥" : "♡"}</span>
      {favorite ? "Favorito" : "Favoritar"}
    </button>
  );
}
