"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useEffect, useState, type FormEvent } from "react";
import { AccountStatusBadge } from "@/components/account-status-badge";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { Spinner } from "@/components/ui/spinner";
import {
  accountErrorMessage,
  blockAccount,
  blockReasonLabel,
  eventLabel,
  getAccount,
  getAccountEvents,
  grantAdmin,
  revokeAdmin,
  roleLabel,
  unblockAccount,
} from "@/lib/account-api";
import { ApiError } from "@/lib/api";
import { getMe } from "@/lib/identity-api";
import type { Account, AccountEvent, BlockReason } from "@/types/account";
import type { UserProfile } from "@/types/identity";

const errMsg = (e: unknown) => (e instanceof ApiError ? accountErrorMessage(e.code, e.status) : "Erro inesperado.");
const when = (iso: string) => new Date(iso).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });
const selectCls =
  "h-12 rounded-2xl border border-line bg-surface px-4 text-base text-ink outline-none focus:border-brand focus:ring-4 focus:ring-brand/15";

export default function AdminUsuarioPage() {
  const { id } = useParams<{ id: string }>();
  const [account, setAccount] = useState<Account | null>(null);
  const [me, setMe] = useState<UserProfile | null>(null);
  const [events, setEvents] = useState<AccountEvent[]>([]);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const reloadEvents = useCallback(() => getAccountEvents(id).then(setEvents).catch(() => {}), [id]);

  useEffect(() => {
    document.title = "Conta · FuelFinder";
    getAccount(id).then(setAccount).catch((e) => setLoadError(errMsg(e)));
    getMe().then(setMe).catch(() => {});
    reloadEvents();
  }, [id, reloadEvents]);

  async function run(action: () => Promise<Account>, message: string) {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      setAccount(await action());
      setNotice(message);
      reloadEvents();
    } catch (e) {
      setError(errMsg(e));
    }
    setBusy(false);
  }

  if (loadError) return <Alert tone="error" title="Ops">{loadError}</Alert>;
  if (!account || !me) {
    return <div role="status" className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>;
  }

  const isSuper = me.roles.includes("SUPER_ADMIN");
  const isSelf = me.id === account.id;
  const targetIsSuper = account.roles.includes("SUPER_ADMIN");
  const targetIsAdmin = account.roles.includes("ADMIN");
  // Mesmas regras do backend (User.canBeModeratedBy): ninguém mexe em si nem no super admin;
  // admin só bloqueia contas comuns e gerentes; só o super admin bloqueia admin.
  const canModerate = !isSelf && !targetIsSuper && (isSuper || !targetIsAdmin);

  return (
    <div className="flex flex-col gap-8">
      <div>
        <Link href="/admin/usuarios" className="text-sm font-semibold text-brand-strong hover:underline">← Usuários</Link>
        <div className="mt-2 flex flex-wrap items-center gap-3">
          <h1 className="text-3xl font-bold tracking-tight text-ink">{account.name}</h1>
          <AccountStatusBadge status={account.status} />
        </div>
        <p className="mt-1 break-all text-muted">{account.email}</p>
        <p className="mt-1 text-sm text-muted">
          {account.roles.map((r) => roleLabel[r]).join(", ")} · conta criada em {when(account.createdAt)}
        </p>
      </div>

      {notice ? <Alert tone="success" title={notice} /> : null}
      {error ? <Alert tone="error" title={error} /> : null}

      {isSelf ? <p className="rounded-2xl bg-sunk p-4 text-sm text-muted">Esta é a sua conta. Para mudar seu nome, use “Minha conta”.</p> : null}
      {targetIsSuper && !isSelf ? <p className="rounded-2xl bg-sunk p-4 text-sm text-muted">O super admin não pode ser alterado.</p> : null}

      {isSuper && !isSelf && !targetIsSuper && account.status !== "PENDING_VERIFICATION" ? (
        <Section title="Administrador">
          <p className="mb-4 text-sm text-muted">
            {targetIsAdmin
              ? "Tirar o papel encerra todas as sessões dessa conta na hora."
              : "A conta recebe o papel no próximo login. Gerentes de posto não podem virar administradores."}
          </p>
          <Button
            type="button"
            loading={busy}
            onClick={() =>
              targetIsAdmin
                ? confirm(`Tirar o papel de administrador de ${account.name}?`) && run(() => revokeAdmin(account.id), "Não é mais administrador.")
                : run(() => grantAdmin(account.id), "Agora é administrador.")
            }
          >
            {targetIsAdmin ? "Tirar papel de administrador" : "Tornar administrador"}
          </Button>
        </Section>
      ) : null}

      {canModerate ? (
        account.status === "BLOCKED" ? (
          <Section title="Conta bloqueada">
            <Button type="button" loading={busy} onClick={() => run(() => unblockAccount(account.id), "Conta desbloqueada.")}>
              Desbloquear conta
            </Button>
          </Section>
        ) : account.status === "ACTIVE" ? (
          <BlockForm busy={busy} onBlock={(reason, note) => run(() => blockAccount(account.id, reason, note), "Conta bloqueada.")} />
        ) : null
      ) : null}

      <Section title="Histórico da conta">
        {events.length === 0 ? (
          <p className="text-muted">Nenhuma alteração registrada.</p>
        ) : (
          <ul className="divide-y divide-line">
            {events.map((ev) => (
              <li key={ev.id} className="py-3 text-sm">
                <p className="font-semibold text-ink">{eventLabel[ev.action]}</p>
                <p className="text-muted">
                  {when(ev.occurredAt)}
                  {ev.reason ? ` · ${blockReasonLabel[ev.reason]}` : ""}
                  {ev.note ? ` · ${ev.note}` : ""}
                  {ev.action === "NAME_CHANGED" ? ` · “${ev.previousValue}” → “${ev.newValue}”` : ""}
                </p>
              </li>
            ))}
          </ul>
        )}
      </Section>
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

function BlockForm({ busy, onBlock }: { busy: boolean; onBlock: (reason: BlockReason, note?: string) => void }) {
  const [reason, setReason] = useState<BlockReason>("ABUSIVE_BEHAVIOR");
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);

  function submit(e: FormEvent) {
    e.preventDefault();
    if (reason === "OTHER" && !note.trim()) return setError("Descreva o motivo.");
    if (!confirm("Bloquear esta conta? Ela sai de todos os aparelhos e não consegue mais entrar.")) return;
    setError(null);
    onBlock(reason, note.trim() || undefined);
  }

  return (
    <Section title="Bloquear conta">
      <form onSubmit={submit} className="flex flex-col gap-4">
        {error ? <Alert tone="error" title={error} /> : null}
        <label className="flex flex-col gap-2">
          <span className="text-sm font-semibold text-ink">Motivo</span>
          <select className={selectCls} value={reason} onChange={(e) => setReason(e.target.value as BlockReason)}>
            {(Object.keys(blockReasonLabel) as BlockReason[]).map((k) => <option key={k} value={k}>{blockReasonLabel[k]}</option>)}
          </select>
        </label>
        <Field id="block-note" label={reason === "OTHER" ? "Observação" : "Observação (opcional)"} maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} />
        <button
          type="submit"
          disabled={busy}
          className="h-12 rounded-full bg-danger px-6 font-semibold text-on-brand transition-opacity hover:opacity-90 disabled:opacity-60"
        >
          {busy ? "Bloqueando..." : "Bloquear conta"}
        </button>
      </form>
    </Section>
  );
}
