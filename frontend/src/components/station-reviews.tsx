"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { getMe } from "@/lib/identity-api";
import {
  createReview,
  deleteReview,
  editReview,
  getRatingSummary,
  listReviews,
  removalLabel,
  removeReviewAsAdmin,
  reviewErrorMessage,
} from "@/lib/review-api";
import { getSession } from "@/lib/session";
import type { RatingSummary, RemovalReason, Review, ReviewScores } from "@/types/review";

const criteria: { key: keyof ReviewScores; label: string }[] = [
  { key: "service", label: "Atendimento" },
  { key: "cleanliness", label: "Estrutura e limpeza" },
  { key: "fuelQuality", label: "Qualidade do combustível" },
  { key: "price", label: "Preço" },
];

const errMsg = (e: unknown) =>
  e instanceof ApiError
    ? reviewErrorMessage(e.code, e.status, e.problem as unknown as { nextAllowedAt?: string })
    : "Erro inesperado.";

const fmt = (n: number | null) => (n === null ? "—" : n.toFixed(1).replace(".", ","));

export function Stars({ value, size = "text-base" }: { value: number; size?: string }) {
  return (
    <span aria-label={`${fmt(value)} de 5`} className={`${size} tracking-tight`}>
      {[1, 2, 3, 4, 5].map((i) => (
        <span key={i} aria-hidden="true" className={i <= Math.round(value) ? "text-lane" : "text-line"}>★</span>
      ))}
    </span>
  );
}

export function StationReviews({ stationId }: { stationId: string }) {
  const pathname = usePathname();
  const [summary, setSummary] = useState<RatingSummary | null>(null);
  const [reviews, setReviews] = useState<Review[] | null>(null);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [logged, setLogged] = useState(false);
  const [isAdmin, setIsAdmin] = useState(false);
  const [editing, setEditing] = useState<Review | null>(null);

  const load = useCallback(() => {
    getRatingSummary(stationId).then(setSummary).catch(() => {});
    listReviews(stationId, 0)
      .then((p) => {
        setReviews(p.items);
        setTotal(p.total);
        setPage(0);
      })
      .catch(() => setReviews([]));
  }, [stationId]);

  useEffect(() => {
    load();
    if (getSession()) {
      setLogged(true);
      getMe()
        .then((u) => setIsAdmin(u.roles.includes("ADMIN") || u.roles.includes("SUPER_ADMIN")))
        .catch(() => setLogged(false));
    }
  }, [load]);

  async function more() {
    const p = await listReviews(stationId, page + 1);
    setReviews((r) => [...(r ?? []), ...p.items]);
    setPage(page + 1);
  }

  return (
    <section className="mt-8">
      <h2 className="text-xl font-bold text-ink">Avaliações</h2>

      <div className="mt-3 rounded-2xl bg-surface p-5 ring-1 ring-line">
        {summary && summary.count > 0 ? (
          <div className="flex flex-wrap items-center gap-6">
            <div className="text-center">
              <p className="text-4xl font-bold text-ink">{fmt(summary.averageRating)}</p>
              <Stars value={summary.averageRating ?? 0} />
              <p className="text-sm text-muted">{summary.count} avaliação(ões)</p>
            </div>
            <dl className="grid flex-1 grid-cols-2 gap-x-6 gap-y-2 text-sm">
              {criteria.map((c) => (
                <div key={c.key} className="flex justify-between gap-2">
                  <dt className="text-muted">{c.label}</dt>
                  <dd className="font-semibold text-ink">{fmt(summary[c.key])}</dd>
                </div>
              ))}
            </dl>
          </div>
        ) : (
          <p className="text-muted">Ainda sem avaliações. Seja o primeiro!</p>
        )}
      </div>

      <div className="mt-4">
        {logged ? (
          <ReviewForm
            key={editing?.id ?? "new"}
            initial={editing}
            onCancel={editing ? () => setEditing(null) : undefined}
            onSubmit={async (data) => {
              if (editing) await editReview(editing.id, data);
              else await createReview(stationId, data);
              setEditing(null);
              load();
            }}
          />
        ) : (
          <p className="rounded-2xl bg-sunk p-4 text-sm text-ink">
            <Link href={`/login?next=${encodeURIComponent(pathname)}`} className="font-semibold text-brand-strong underline">Entre na sua conta</Link> para avaliar este posto.
          </p>
        )}
      </div>

      {reviews === null ? (
        <div className="mt-4 flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando avaliações...</div>
      ) : (
        <ul className="mt-4 flex flex-col gap-3">
          {reviews.map((r) => (
            <ReviewItem key={r.id} review={r} isAdmin={isAdmin} onEdit={() => setEditing(r)} onChanged={load} />
          ))}
        </ul>
      )}
      {reviews && reviews.length < total ? (
        <button type="button" onClick={more} className="mt-3 w-full rounded-full py-3 text-sm font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft">
          Ver mais avaliações
        </button>
      ) : null}
    </section>
  );
}

function ReviewForm({
  initial,
  onSubmit,
  onCancel,
}: {
  initial: Review | null;
  onSubmit: (data: ReviewScores & { comment: string | null }) => Promise<void>;
  onCancel?: () => void;
}) {
  const [scores, setScores] = useState<Partial<ReviewScores>>(initial?.scores ?? {});
  const [comment, setComment] = useState(initial?.comment ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [ok, setOk] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (criteria.some((c) => !scores[c.key])) return setError("Dê uma nota de 1 a 5 em cada item.");
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ ...(scores as ReviewScores), comment: comment.trim() || null });
      setOk(true);
      setScores({});
      setComment("");
    } catch (err) {
      setError(errMsg(err));
    }
    setBusy(false);
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4 rounded-2xl bg-surface p-5 ring-1 ring-line">
      <p className="font-semibold text-ink">{initial ? "Editar minha avaliação" : "Avaliar este posto"}</p>
      {error ? <Alert tone="error" title={error} /> : null}
      {ok && !initial ? <Alert tone="success" title="Avaliação publicada. Obrigado!" /> : null}
      {criteria.map((c) => (
        <fieldset key={c.key} className="flex flex-wrap items-center justify-between gap-2">
          <legend className="sr-only">{c.label}</legend>
          <span className="text-sm text-ink">{c.label}</span>
          <span className="flex gap-1">
            {[1, 2, 3, 4, 5].map((n) => (
              <button
                key={n}
                type="button"
                aria-label={`${c.label}: ${n}`}
                aria-pressed={scores[c.key] === n}
                onClick={() => setScores((s) => ({ ...s, [c.key]: n }))}
                className={`text-2xl leading-none transition-transform hover:scale-110 ${(scores[c.key] ?? 0) >= n ? "text-lane" : "text-line"}`}
              >
                ★
              </button>
            ))}
          </span>
        </fieldset>
      ))}
      <label className="flex flex-col gap-2">
        <span className="text-sm font-semibold text-ink">Comentário (opcional)</span>
        <textarea
          maxLength={500}
          rows={3}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
          className="rounded-2xl border border-line bg-surface p-3 text-base text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15"
        />
        <span className="text-right text-xs text-muted">{comment.length}/500</span>
      </label>
      <div className="flex gap-3">
        <Button type="submit" loading={busy} className="flex-1">{initial ? "Salvar" : "Publicar avaliação"}</Button>
        {onCancel ? (
          <button type="button" onClick={onCancel} className="rounded-full px-5 font-semibold text-ink ring-1 ring-line">Cancelar</button>
        ) : null}
      </div>
    </form>
  );
}

function ReviewItem({ review, isAdmin, onEdit, onChanged }: { review: Review; isAdmin: boolean; onEdit: () => void; onChanged: () => void }) {
  const [error, setError] = useState<string | null>(null);
  const [moderating, setModerating] = useState(false);
  const [reason, setReason] = useState<RemovalReason>("OFFENSIVE");
  const [note, setNote] = useState("");
  const canEdit = review.mine && review.editableUntil && new Date(review.editableUntil) > new Date();

  async function remove() {
    if (!confirm("Excluir sua avaliação? Você só poderá avaliar este posto de novo depois de 7 dias.")) return;
    try {
      await deleteReview(review.id);
      onChanged();
    } catch (e) {
      setError(errMsg(e));
    }
  }

  async function moderate() {
    if (reason === "OTHER" && !note.trim()) return setError("Descreva o motivo.");
    try {
      await removeReviewAsAdmin(review.id, reason, note.trim() || undefined);
      onChanged();
    } catch (e) {
      setError(errMsg(e));
    }
  }

  return (
    <li className="rounded-2xl bg-surface p-4 ring-1 ring-line">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Stars value={review.overall} />
          <span className="font-semibold text-ink">{fmt(review.overall)}</span>
          {review.mine ? <span className="rounded-full bg-brand-soft px-2 py-0.5 text-xs font-semibold text-brand-strong">Sua</span> : null}
        </div>
        <span className="text-xs text-muted">{new Date(review.createdAt).toLocaleDateString("pt-BR")}</span>
      </div>
      {review.comment ? <p className="mt-2 whitespace-pre-line text-ink">{review.comment}</p> : null}
      <p className="mt-2 text-xs text-muted">
        {criteria.map((c) => `${c.label} ${review.scores[c.key]}`).join(" · ")}
      </p>
      {error ? <p className="mt-2 text-sm font-medium text-danger">{error}</p> : null}
      <div className="mt-2 flex flex-wrap gap-3 text-sm font-semibold">
        {canEdit ? <button type="button" onClick={onEdit} className="text-brand-strong hover:underline">Editar</button> : null}
        {review.mine ? <button type="button" onClick={remove} className="text-danger hover:underline">Excluir</button> : null}
        {isAdmin && !review.mine ? (
          <button type="button" onClick={() => setModerating((m) => !m)} className="text-danger hover:underline">Remover (moderação)</button>
        ) : null}
      </div>
      {moderating ? (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <select aria-label="Motivo da remoção" value={reason} onChange={(e) => setReason(e.target.value as RemovalReason)} className="h-10 rounded-xl border border-line bg-surface px-3 text-sm text-ink">
            {(Object.keys(removalLabel) as RemovalReason[]).map((k) => <option key={k} value={k}>{removalLabel[k]}</option>)}
          </select>
          {reason === "OTHER" ? (
            <input aria-label="Observação" maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} placeholder="Observação" className="h-10 flex-1 rounded-xl border border-line bg-surface px-3 text-sm text-ink" />
          ) : null}
          <button type="button" onClick={moderate} className="h-10 rounded-full bg-danger px-4 text-sm font-semibold text-on-brand">Remover</button>
        </div>
      ) : null}
    </li>
  );
}
