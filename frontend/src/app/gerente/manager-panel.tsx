"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { StationStatus } from "@/components/station-status";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { Spinner } from "@/components/ui/spinner";
import { ApiError } from "@/lib/api";
import { fuelLabel, formatPrice, formatUpdatedAt } from "@/lib/fuel-format";
import {
  closeMyStation,
  getFuelAudit,
  getMyFuels,
  getMyStation,
  getStationAudit,
  managerErrorMessage,
  markAvailable,
  markUnavailable,
  operationalLabel,
  publishPrice,
  reopenMyStation,
} from "@/lib/manager-api";
import { FUEL_TYPES, type Fuel, type FuelAuditEvent, type FuelType, type OperationalReason } from "@/types/fuel";
import type { Station, StationAuditEvent } from "@/types/station";

const errMsg = (e: unknown) => (e instanceof ApiError ? managerErrorMessage(e.code, e.status) : "Erro inesperado.");
const selectCls =
  "h-12 rounded-2xl border border-line bg-surface px-4 text-base text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15";

export function ManagerPanel() {
  const router = useRouter();
  const pathname = usePathname();
  const [station, setStation] = useState<Station | null>(null);
  const [fuels, setFuels] = useState<Fuel[]>([]);
  const [error, setError] = useState<string | null>(null);

  const reloadFuels = useCallback(() => getMyFuels().then((f) => setFuels(f.fuels)), []);

  useEffect(() => {
    getMyStation()
      .then((s) => {
        setStation(s);
        return reloadFuels();
      })
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) router.replace(`/login?next=${encodeURIComponent(pathname)}`);
        else setError(errMsg(e));
      });
  }, [pathname, reloadFuels, router]);

  if (error) return <Alert tone="error" title="Não deu pra abrir o seu posto">{error}</Alert>;
  if (!station) return <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>;

  return (
    <div className="flex flex-col gap-8">
      <div>
        <p className="text-sm font-semibold text-brand-strong">Área do gerente</p>
        <div className="mt-1 flex flex-wrap items-center gap-3">
          <h1 className="text-3xl font-bold tracking-tight text-ink">{station.name}</h1>
          <StationStatus status={station.operatingStatus} />
        </div>
        <Link href={`/postos/${station.id}`} className="mt-1 inline-block text-sm text-muted hover:underline">Ver página pública →</Link>
      </div>

      <Section title="Preços">
        <div className="flex flex-col gap-4">
          {FUEL_TYPES.map((t) => (
            <FuelRow key={t} type={t} fuel={fuels.find((f) => f.fuel === t)} onChange={reloadFuels} />
          ))}
        </div>
      </Section>

      <ClosureSection station={station} onChange={setStation} />
      <AuditSection key={fuels.map((f) => f.price + String(f.available)).join()} />
      <StationAuditSection key={station.operatingStatus} />
    </div>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="rounded-3xl bg-surface p-5 ring-1 ring-line sm:p-6">
      <h2 className="mb-4 text-xl font-bold text-ink">{title}</h2>
      {children}
    </section>
  );
}

function FuelRow({ type, fuel, onChange }: { type: FuelType; fuel?: Fuel; onChange: () => Promise<unknown> }) {
  const [value, setValue] = useState(fuel ? fuel.price.toFixed(2).replace(".", ",") : "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [ok, setOk] = useState<string | null>(null);
  const [outlier, setOutlier] = useState<string | null>(null);
  const [reason, setReason] = useState<OperationalReason>("TEMPORARY_SHORTAGE");
  const [note, setNote] = useState("");
  // Justificativa pedida quando a API responde PRICE_OUT_OF_RANGE (422).
  const [justification, setJustification] = useState<OperationalReason | "">("");
  const [justNote, setJustNote] = useState("");

  async function save(e: FormEvent, confirm = false) {
    e.preventDefault();
    const price = Number(value.replace(",", "."));
    if (!value.trim() || Number.isNaN(price) || price <= 0 || price > 99.999) return setError("Preço entre R$ 0,01 e R$ 99,99.");
    if (confirm && justification === "OTHER" && !justNote.trim()) return setError("Descreva a justificativa.");
    setBusy(true);
    setError(null);
    setOk(null);
    try {
      await publishPrice(type, price, confirm, confirm && justification ? justification : undefined, confirm ? justNote.trim() || undefined : undefined);
      setOutlier(null);
      setJustification("");
      setJustNote("");
      setOk("Preço publicado.");
      await onChange();
    } catch (err) {
      if (err instanceof ApiError && err.code === "PRICE_OUT_OF_RANGE") {
        const p = err.problem as unknown as { reference?: number; deviationPercent?: number };
        setOutlier(
          `Esse preço está ${Math.abs(p.deviationPercent ?? 0).toFixed(0)}% ${(p.deviationPercent ?? 0) > 0 ? "acima" : "abaixo"} da referência (${p.reference ? formatPrice(p.reference) : "—"}). Para publicar, informe a justificativa.`,
        );
      } else setError(errMsg(err));
    }
    setBusy(false);
  }

  async function toggle() {
    if (!fuel) return;
    if (fuel.available && reason === "OTHER" && !note.trim()) return setError("Descreva o motivo da falta.");
    setBusy(true);
    setError(null);
    try {
      if (fuel.available) await markUnavailable(type, reason, note.trim() || undefined);
      else await markAvailable(type);
      await onChange();
    } catch (err) {
      setError(errMsg(err));
    }
    setBusy(false);
  }

  return (
    <div className="rounded-2xl bg-sunk p-4">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="font-semibold text-ink">{fuelLabel[type]}</p>
        <p className="text-sm text-muted">
          {fuel ? (
            <>
              {formatPrice(fuel.price)} · {formatUpdatedAt(fuel.priceUpdatedAt)}
              {!fuel.available ? <span className="ml-2 font-semibold text-danger">em falta</span> : null}
            </>
          ) : (
            "Sem preço publicado"
          )}
        </p>
      </div>
      <form onSubmit={(e) => save(e)} className="mt-3 flex flex-wrap items-end gap-3">
        <div className="min-w-[9rem] flex-1">
          <Field id={`price-${type}`} label="Novo preço (R$/L)" inputMode="decimal" placeholder="6,19" value={value} onChange={(e) => setValue(e.target.value)} />
        </div>
        <Button type="submit" loading={busy}>Publicar</Button>
      </form>
      {outlier ? (
        <div role="dialog" aria-label="Justificar preço fora da faixa" className="mt-3 flex flex-col gap-3 rounded-2xl bg-lane/25 p-4 text-sm text-ink">
          <p className="font-semibold">Preço fora do padrão</p>
          <p>{outlier}</p>
          <label className="flex flex-col gap-1">
            <span className="font-semibold">Justificativa</span>
            <select
              className={`${selectCls} h-11 text-sm`}
              value={justification}
              onChange={(e) => setJustification(e.target.value as OperationalReason | "")}
            >
              <option value="">Sem motivo operacional (só confirmar)</option>
              {(Object.keys(operationalLabel) as OperationalReason[]).map((k) => <option key={k} value={k}>{operationalLabel[k]}</option>)}
            </select>
          </label>
          <Field
            id={`just-${type}`}
            label={justification === "OTHER" ? "Descreva o motivo" : "Observação (opcional)"}
            maxLength={300}
            value={justNote}
            onChange={(e) => setJustNote(e.target.value)}
          />
          <div className="flex gap-2">
            <button type="button" disabled={busy} onClick={(e) => save(e as unknown as FormEvent, true)} className="rounded-full bg-ink px-4 py-2 font-semibold text-canvas disabled:opacity-60">Publicar mesmo assim</button>
            <button type="button" onClick={() => { setOutlier(null); setJustification(""); setJustNote(""); }} className="rounded-full px-4 py-2 font-semibold text-ink ring-1 ring-line">Cancelar</button>
          </div>
        </div>
      ) : null}
      {fuel ? (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          {fuel.available ? (
            <select aria-label="Motivo da falta" className={`${selectCls} h-10 text-sm`} value={reason} onChange={(e) => setReason(e.target.value as OperationalReason)}>
              {(Object.keys(operationalLabel) as OperationalReason[]).map((k) => <option key={k} value={k}>{operationalLabel[k]}</option>)}
            </select>
          ) : null}
          {fuel.available && reason === "OTHER" ? (
            <input
              aria-label="Descreva o motivo da falta"
              placeholder="Descreva o motivo"
              maxLength={300}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              className={`${selectCls} h-10 flex-1 text-sm`}
            />
          ) : null}
          <button type="button" onClick={toggle} disabled={busy} className="h-10 rounded-full px-4 text-sm font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft disabled:opacity-60">
            {fuel.available ? "Marcar em falta" : "Voltou a ter"}
          </button>
        </div>
      ) : null}
      {error ? <p className="mt-2 text-sm font-medium text-danger">{error}</p> : null}
      {ok ? <p className="mt-2 text-sm font-medium text-success">{ok}</p> : null}
    </div>
  );
}

function ClosureSection({ station, onChange }: { station: Station; onChange: (s: Station) => void }) {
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
      onChange(closed ? await reopenMyStation() : await closeMyStation(reason.trim()));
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
          <p className="text-ink">Fechado: <strong>{station.temporaryClosure?.reason}</strong></p>
        ) : (
          <Field id="closeReason" label="Motivo" maxLength={200} placeholder="Ex.: falta de energia" value={reason} onChange={(e) => setReason(e.target.value)} />
        )}
        <Button type="submit" loading={busy}>{closed ? "Reabrir posto" : "Fechar temporariamente"}</Button>
      </form>
    </Section>
  );
}

const auditLabel: Record<FuelAuditEvent["action"], string> = {
  OUTLIER_FLAGGED: "Preço fora da faixa (bloqueado)",
  OUTLIER_CONFIRMED: "Preço fora da faixa confirmado",
  MARKED_UNAVAILABLE: "Marcado em falta",
  REACTIVATED: "Voltou a ter",
};

function AuditSection() {
  const [events, setEvents] = useState<FuelAuditEvent[] | null>(null);
  useEffect(() => {
    getFuelAudit().then(setEvents).catch(() => setEvents([]));
  }, []);

  return (
    <Section title="Histórico de ocorrências">
      {events === null ? (
        <div className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
      ) : events.length === 0 ? (
        <p className="text-muted">Nenhuma ocorrência ainda.</p>
      ) : (
        <ul className="divide-y divide-line">
          {events.map((ev, i) => (
            <li key={i} className="py-3 text-sm">
              <p className="font-semibold text-ink">{fuelLabel[ev.fuel]} · {auditLabel[ev.action]}</p>
              <p className="text-muted">{new Date(ev.occurredAt).toLocaleString("pt-BR")}{ev.details ? ` · ${ev.details}` : ""}</p>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

const stationAuditLabel: Record<StationAuditEvent["action"], string> = {
  CREATED: "Posto cadastrado",
  UPDATED: "Dados do posto alterados",
  TEMPORARILY_CLOSED: "Fechado temporariamente",
  REOPENED: "Reaberto",
  INACTIVATED: "Posto inativado",
  MANAGER_ASSIGNED: "Gerente vinculado",
  MANAGER_REPLACED: "Gerente substituído",
  MANAGER_REMOVED: "Gerente desligado",
};

// Trilha de auditoria do posto (AuditEventResponse): cadastro, fechamentos e troca de gerente.
function StationAuditSection() {
  const [events, setEvents] = useState<StationAuditEvent[] | null>(null);
  useEffect(() => {
    getStationAudit().then(setEvents).catch(() => setEvents([]));
  }, []);

  return (
    <Section title="Histórico do posto">
      {events === null ? (
        <div className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
      ) : events.length === 0 ? (
        <p className="text-muted">Nenhum registro ainda.</p>
      ) : (
        <ul className="divide-y divide-line">
          {events.map((ev, i) => (
            <li key={i} className="py-3 text-sm">
              <p className="font-semibold text-ink">{stationAuditLabel[ev.action] ?? ev.action}</p>
              <p className="text-muted">{new Date(ev.occurredAt).toLocaleString("pt-BR")}{ev.details ? ` · ${ev.details}` : ""}</p>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}
