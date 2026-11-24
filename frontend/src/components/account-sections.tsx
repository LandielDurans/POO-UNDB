"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { Spinner } from "@/components/ui/spinner";
import { accountErrorMessage, listMySessions, revokeMySession, updateMyName } from "@/lib/account-api";
import { ApiError } from "@/lib/api";
import { clearSession } from "@/lib/session";
import { validateName } from "@/lib/validation";
import type { Session } from "@/types/account";
import type { UserProfile } from "@/types/identity";

const errMsg = (e: unknown) => (e instanceof ApiError ? accountErrorMessage(e.code, e.status) : "Erro inesperado.");
const when = (iso: string) => new Date(iso).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });

// Editar o próprio nome (e-mail e papéis não são editáveis).
export function EditName({ user, onSaved }: { user: UserProfile; onSaved: (u: UserProfile) => void }) {
  const [editing, setEditing] = useState(false);
  const [name, setName] = useState(user.name);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = validateName(name);
    setError(v);
    if (v) return;
    setSaving(true);
    try {
      onSaved(await updateMyName(name.trim()));
      setEditing(false);
    } catch (err) {
      setError(errMsg(err));
    }
    setSaving(false);
  }

  if (!editing) {
    return (
      <button type="button" onClick={() => setEditing(true)} className="text-sm font-semibold text-brand-strong hover:underline">
        Editar nome
      </button>
    );
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-2xl bg-surface p-4 ring-1 ring-line">
      <Field id="new-name" label="Seu nome" value={name} maxLength={100} onChange={(e) => setName(e.target.value)} error={error} />
      <div className="flex gap-2">
        <Button type="submit" loading={saving} className="flex-1">Salvar</Button>
        <button
          type="button"
          onClick={() => { setEditing(false); setName(user.name); setError(null); }}
          className="rounded-full px-5 font-semibold text-ink ring-1 ring-line"
        >
          Cancelar
        </button>
      </div>
    </form>
  );
}

// Sessões abertas (aparelhos onde a pessoa está logada). Encerrar a atual equivale a sair.
export function MySessions() {
  const router = useRouter();
  const [sessions, setSessions] = useState<Session[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    listMySessions().then(setSessions).catch((e) => setError(errMsg(e)));
  }, []);

  async function end(s: Session) {
    if (s.current && !confirm("Essa é a sessão deste aparelho. Encerrar vai te deslogar aqui. Continuar?")) return;
    setBusy(s.id);
    setError(null);
    try {
      await revokeMySession(s.id);
      if (s.current) {
        clearSession();
        router.push("/login");
        return;
      }
      setSessions((list) => list?.filter((x) => x.id !== s.id) ?? null);
    } catch (e) {
      setError(errMsg(e));
    }
    setBusy(null);
  }

  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-lg font-bold text-ink">Aparelhos conectados</h2>
      {error ? <Alert tone="error" title={error} /> : null}
      {sessions === null && !error ? (
        <div className="flex items-center gap-3 text-muted"><Spinner className="h-5 w-5" /> Carregando...</div>
      ) : null}
      <ul className="divide-y divide-line rounded-2xl bg-surface ring-1 ring-line sm:bg-sunk">
        {sessions?.map((s) => (
          <li key={s.id} className="flex items-center justify-between gap-3 px-5 py-4">
            <div className="min-w-0">
              <p className="font-semibold text-ink">
                {s.current ? "Este aparelho" : "Outro aparelho"}
                {s.current ? <span className="ml-2 rounded-full bg-brand-soft px-2 py-0.5 text-xs text-brand-strong">atual</span> : null}
              </p>
              <p className="text-sm text-muted">Entrou em {when(s.createdAt)} · último uso {when(s.lastRefreshedAt)}</p>
            </div>
            <button
              type="button"
              onClick={() => end(s)}
              disabled={busy === s.id}
              className="shrink-0 rounded-full px-4 py-2 text-sm font-semibold text-danger ring-1 ring-line hover:bg-danger/10 disabled:opacity-60"
            >
              Encerrar
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
