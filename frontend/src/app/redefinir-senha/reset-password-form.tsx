"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { ApiError } from "@/lib/api";
import { confirmPasswordReset } from "@/lib/password-api";
import { clearSession } from "@/lib/session";
import { PASSWORD_MAX, PASSWORD_MIN, validatePassword } from "@/lib/validation";

export function ResetPasswordForm() {
  const token = useSearchParams().get("token");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [confirmError, setConfirmError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const [linkInvalid, setLinkInvalid] = useState(!token);
  const [done, setDone] = useState(false);
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!token) return;
    setServerError(null);
    const pError = validatePassword(password);
    const cError = pError ? null : confirm !== password ? "As senhas não são iguais." : null;
    setPasswordError(pError);
    setConfirmError(cError);
    if (pError || cError) return;

    setLoading(true);
    try {
      await confirmPasswordReset(token, password);
      // O backend encerra todas as sessões: limpa a local também, para entrar com a senha nova.
      clearSession();
      setDone(true);
    } catch (err) {
      if (err instanceof ApiError && err.code === "INVALID_PASSWORD_RESET_TOKEN") setLinkInvalid(true);
      else if (err instanceof ApiError && err.status === 400)
        setPasswordError(`A senha precisa ter entre ${PASSWORD_MIN} e ${PASSWORD_MAX} caracteres.`);
      else setServerError(err instanceof ApiError && err.status === 0 ? "Sem conexão com o servidor." : "Não deu pra trocar a senha agora. Tenta de novo.");
    }
    setLoading(false);
  }

  if (done) {
    return (
      <Alert tone="success" title="Senha alterada!">
        Por segurança, você saiu de todos os aparelhos.{" "}
        <Link href="/login" className="font-semibold text-brand-strong underline">
          Entrar com a senha nova
        </Link>
      </Alert>
    );
  }

  if (linkInvalid) {
    return (
      <div className="flex flex-col gap-4">
        <Alert tone="error" title="Esse link não vale mais">
          Ele pode ter vencido (dura 30 minutos), já ter sido usado ou sido trocado por um pedido mais novo.
        </Alert>
        <Link
          href="/esqueci-senha"
          className="inline-flex h-12 items-center justify-center rounded-full bg-brand px-6 font-semibold text-on-brand hover:bg-brand-strong"
        >
          Pedir um link novo
        </Link>
      </div>
    );
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
      {serverError ? <Alert tone="error" title="Ops">{serverError}</Alert> : null}
      <Field
        id="new-password"
        label="Senha nova"
        type="password"
        autoComplete="new-password"
        hint={`Mínimo de ${PASSWORD_MIN} caracteres.`}
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        error={passwordError}
      />
      <Field
        id="confirm-password"
        label="Repita a senha nova"
        type="password"
        autoComplete="new-password"
        value={confirm}
        onChange={(e) => setConfirm(e.target.value)}
        error={confirmError}
      />
      <Button type="submit" loading={loading} className="mt-2">
        Salvar senha nova
      </Button>
    </form>
  );
}
