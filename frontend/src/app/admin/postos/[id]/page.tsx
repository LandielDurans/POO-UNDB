"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { StatusBadge } from "../admin-station-list";
import { StationForm } from "@/components/station-form";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import {
  adminGetStation,
  assignManager,
  closeStation,
  getManager,
  inactivateStation,
  inactivationLabel,
  managerEndLabel,
  removeManager,
  reopenStation,
  stationErrorMessage,
  updateStation,
} from "@/lib/admin-station-api";
import type { InactivationReason, ManagerEndReason, Station, StationManager } from "@/types/station";

const errMsg = (err: unknown) =>
  err instanceof ApiError ? stationErrorMessage(err.code, err.status) : "Erro inesperado.";

const selectCls =
  "h-12 rounded-2xl border border-line bg-surface px-4 text-base text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15";

export default function AdminPostoPage() {
  const { id } = useParams<{ id: string }>();
  const [station, setStation] = useState<Station | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    adminGetStation(id).then(setStation).catch((e) => setLoadError(errMsg(e)));
  }, [id]);

  const done = useCallback((s: Station, msg: string) => {
    setStation(s);
    setNotice(msg);
    window.scrollTo({ top: 0, behavior: "smooth" });
  }, []);

  if (loadError) return <Alert tone="error" title="Ops">{loadError}</Alert>;
  if (!station) {
    return <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>;
  }

  const inactive = station.status === "INACTIVE";

  return (
    <div className="flex flex-col gap-8">
      <div>
        <Link href="/admin/postos" className="text-sm font-semibold text-brand-strong hover:underline">← Postos</Link>
        <div className="mt-2 flex flex-wrap items-center gap-3">
          <h1 className="text-3xl font-bold tracking-tight text-ink">{station.name}</h1>
          <StatusBadge station={station} />
        </div>
        {!inactive ? (
          <Link href={`/postos/${station.id}`} className="mt-1 inline-block text-sm text-muted hover:underline">Ver página pública →</Link>
        ) : null}
      </div>

      {notice ? <Alert tone="success" title={notice} /> : null}

      {inactive ? (
        <Alert tone="error" title="Posto inativo">
          {station.inactivation ? inactivationLabel[station.inactivation.reason] : null}
          {station.inactivation?.note ? ` — ${station.inactivation.note}` : null}. Postos inativos não podem ser alterados.
        </Alert>
      ) : (
        <>
          <Section title="Dados do posto">
            <StationForm
              key={station.id + station.name}
              initial={station}
              submitLabel="Salvar alterações"
              onSubmit={async (data) => {
                try {
                  done(await updateStation(id, data), "Dados salvos.");
                  return null;
                } catch (e) {
                  return errMsg(e);
                }
              }}
            />
          </Section>
          <ClosureSection station={station} onDone={done} />
          <ManagerSection stationId={id} />
          <InactivationSection station={station} onDone={done} />
        </>
      )}
    </div>
  );
}

function Section({ title, children, danger }: { title: string; children: React.ReactNode; danger?: boolean }) {
  return (
    <section className={`rounded-3xl bg-surface p-5 ring-1 sm:p-6 ${danger ? "ring-danger/30" : "ring-line"}`}>
      <h2 className="mb-4 text-xl font-bold text-ink">{title}</h2>
      {children}
    </section>
  );
}

function ClosureSection({ station, onDone }: { station: Station; onDone: (s: Station, m: string) => void }) {
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const closed = station.operatingStatus === "TEMPORARILY_CLOSED";

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!closed && !reason.trim()) return setError("Informe o motivo.");
    setBusy(true);
    setError(null);
    try {
      onDone(closed ? await reopenStation(station.id) : await closeStation(station.id, reason.trim()), closed ? "Posto reaberto." : "Posto fechado temporariamente.");
      setReason("");
    } catch (err) {
      setError(errMsg(err));
    }
    setBusy(false);
  }

  return (
    <Section title="Fechamento temporário">
      <form onSubmit={submit} className="flex flex-col gap-4">
        {error ? <Alert tone="error" title={error} /> : null}
        {closed ? (
          <p className="text-ink">Fechado desde {new Date(station.temporaryClosure!.since).toLocaleString("pt-BR")}: <strong>{station.temporaryClosure!.reason}</strong></p>
        ) : (
          <Field id="closeReason" label="Motivo" maxLength={200} placeholder="Ex.: reforma, falta de energia" value={reason} onChange={(e) => setReason(e.target.value)} />
        )}
        <Button type="submit" loading={busy}>{closed ? "Reabrir posto" : "Fechar temporariamente"}</Button>
      </form>
    </Section>
  );
}

function ManagerSection({ stationId }: { stationId: string }) {
  const [manager, setManager] = useState<StationManager | null | undefined>(undefined);
  const [email, setEmail] = useState("");
  const [reason, setReason] = useState<ManagerEndReason>("REPLACED");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [ok, setOk] = useState<string | null>(null);

  useEffect(() => {
    getManager(stationId)
      .then(setManager)
      .catch((e) => (e instanceof ApiError && e.status === 404 ? setManager(null) : setError(errMsg(e))));
  }, [stationId]);

  async function assign(e: FormEvent) {
    e.preventDefault();
    if (!email.trim()) return setError("Informe o e-mail da conta.");
    if (manager && reason === "OTHER" && !note.trim()) return setError("Descreva o motivo.");
    setBusy(true);
    setError(null);
    setOk(null);
    try {
      setManager(await assignManager(stationId, email.trim(), manager ? reason : undefined, note.trim() || undefined));
      setOk("Gerente vinculado. Ele recebe o acesso no próximo login.");
      setEmail("");
      setNote("");
    } catch (err) {
      setError(errMsg(err));
    }
    setBusy(false);
  }

  async function remove() {
    const r = (reason === "REPLACED" ? "DISMISSED" : reason) as Exclude<ManagerEndReason, "REPLACED">;
    if (r === "OTHER" && !note.trim()) return setError("Descreva o motivo.");
    if (!confirm(`Remover ${manager?.name} da gerência? Ele perde o acesso na hora.`)) return;
    setBusy(true);
    setError(null);
    try {
      await removeManager(stationId, r, note.trim() || undefined);
      setManager(null);
      setOk("Gerente removido.");
    } catch (err) {
      setError(errMsg(err));
    }
    setBusy(false);
  }

  return (
    <Section title="Gerente do posto">
      <div className="flex flex-col gap-4">
        {error ? <Alert tone="error" title={error} /> : null}
        {ok ? <Alert tone="success" title={ok} /> : null}
        {manager === undefined ? (
          <div className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
        ) : manager ? (
          <div className="rounded-2xl bg-sunk p-4">
            <p className="font-semibold text-ink">{manager.name}</p>
            <p className="text-sm text-muted">{manager.email} · desde {new Date(manager.since).toLocaleDateString("pt-BR")}</p>
          </div>
        ) : (
          <p className="text-muted">Nenhum gerente vinculado. A conta precisa existir e estar ativa (e-mail confirmado).</p>
        )}

        <form onSubmit={assign} className="flex flex-col gap-4">
          <Field id="managerEmail" type="email" label={manager ? "Substituir por (e-mail)" : "E-mail do gerente"} value={email} onChange={(e) => setEmail(e.target.value)} />
          {manager ? (
            <>
              <label className="flex flex-col gap-2">
                <span className="text-sm font-semibold text-ink">Motivo da saída do atual</span>
                <select className={selectCls} value={reason} onChange={(e) => setReason(e.target.value as ManagerEndReason)}>
                  {(Object.keys(managerEndLabel) as ManagerEndReason[]).map((k) => <option key={k} value={k}>{managerEndLabel[k]}</option>)}
                </select>
              </label>
              {reason === "OTHER" ? <Field id="managerNote" label="Observação" maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} /> : null}
            </>
          ) : null}
          <Button type="submit" loading={busy}>{manager ? "Substituir gerente" : "Vincular gerente"}</Button>
          {manager ? (
            <button type="button" onClick={remove} disabled={busy} className="h-12 rounded-full text-sm font-semibold text-danger hover:bg-danger/10 disabled:opacity-60">
              Remover gerente {reason === "REPLACED" ? "(motivo: desligamento)" : `(motivo: ${managerEndLabel[reason].toLowerCase()})`}
            </button>
          ) : null}
        </form>
      </div>
    </Section>
  );
}

function InactivationSection({ station, onDone }: { station: Station; onDone: (s: Station, m: string) => void }) {
  const [reason, setReason] = useState<InactivationReason>("PERMANENTLY_CLOSED");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (reason === "OTHER" && !note.trim()) return setError("Descreva o motivo.");
    if (!confirm(`Inativar "${station.name}"? Ele some da busca pública e não pode mais ser alterado.`)) return;
    setBusy(true);
    setError(null);
    try {
      onDone(await inactivateStation(station.id, reason, note.trim() || undefined), "Posto inativado.");
    } catch (err) {
      setError(errMsg(err));
      setBusy(false);
    }
  }

  return (
    <Section title="Inativar posto" danger>
      <form onSubmit={submit} className="flex flex-col gap-4">
        {error ? <Alert tone="error" title={error} /> : null}
        <p className="text-sm text-muted">O posto não é apagado: o histórico fica guardado, mas ele some da busca e o gerente perde o acesso.</p>
        <label className="flex flex-col gap-2">
          <span className="text-sm font-semibold text-ink">Motivo</span>
          <select className={selectCls} value={reason} onChange={(e) => setReason(e.target.value as InactivationReason)}>
            {(Object.keys(inactivationLabel) as InactivationReason[]).map((k) => <option key={k} value={k}>{inactivationLabel[k]}</option>)}
          </select>
        </label>
        {reason === "OTHER" ? <Field id="inactNote" label="Observação" maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} /> : null}
        <button type="submit" disabled={busy} className="h-12 rounded-full bg-danger px-6 font-semibold text-on-brand transition-opacity hover:opacity-90 disabled:opacity-60">
          {busy ? "Inativando..." : "Inativar posto"}
        </button>
      </form>
    </Section>
  );
}
