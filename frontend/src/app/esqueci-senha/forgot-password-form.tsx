"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { ApiError } from "@/lib/api";
import { requestPasswordReset } from "@/lib/password-api";
import { validateEmail } from "@/lib/validation";

export function ForgotPasswordForm() {
  const [email, setEmail] = useState("");
  const [emailError, setEmailError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);
    const error = validateEmail(email.trim());
    setEmailError(error);
    if (error) return;

    setLoading(true);
    try {
      await requestPasswordReset(email.trim());
      setSent(true);
    } catch (err) {
      setServerError(
        err instanceof ApiError && err.status === 0
          ? "Sem conexão com o servidor. Tenta de novo."
          : "Não deu pra enviar agora. Tenta de novo daqui a pouco.",
      );
    }
    setLoading(false);
  }

  // A resposta é a mesma com ou sem conta: a tela não confirma se o e-mail existe.
  if (sent) {
    return (
      <div className="flex flex-col gap-4">
        <Alert tone="success" title="Confira seu e-mail">
          Se existir uma conta com <strong>{email.trim()}</strong>, enviamos um link para criar uma senha nova. Ele
          vale por 30 minutos e só pode ser usado uma vez.
        </Alert>
        <p className="text-sm text-muted">
          Não chegou? Veja a caixa de spam ou peça de novo daqui a 2 minutos.
        </p>
        <button
          type="button"
          onClick={() => setSent(false)}
          className="h-12 rounded-full text-sm font-semibold text-brand-strong ring-1 ring-line hover:bg-brand-soft"
        >
          Enviar de novo
        </button>
        <Link href="/login" className="text-center text-sm font-semibold text-brand-strong underline-offset-4 hover:underline">
          Voltar para entrar
        </Link>
      </div>
    );
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
      {serverError ? <Alert tone="error" title="Ops">{serverError}</Alert> : null}
      <Field
        id="email"
        label="E-mail da sua conta"
        type="email"
        autoComplete="email"
        placeholder="voce@exemplo.com"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        error={emailError}
      />
      <Button type="submit" loading={loading} className="mt-2">
        Enviar link
      </Button>
      <p className="mt-2 text-center text-sm text-muted">
        Lembrou?{" "}
        <Link href="/login" className="font-semibold text-brand-strong underline-offset-4 hover:underline">
          Entrar
        </Link>
      </p>
    </form>
  );
}
