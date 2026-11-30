"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field } from "@/components/ui/field";
import { ApiError } from "@/lib/api";
import { login } from "@/lib/identity-api";
import { validateEmail } from "@/lib/validation";

export function LoginForm() {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [emailError, setEmailError] = useState<string | null>(null);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);

    const eError = validateEmail(email.trim());
    const pError = password ? null : "Digite sua senha.";
    setEmailError(eError);
    setPasswordError(pError);
    if (eError || pError) return;

    setLoading(true);
    try {
      await login({ email: email.trim(), password });
      // ?next= volta pra onde a pessoa estava (ex.: a rota). Só aceita caminho interno.
      const next = new URLSearchParams(window.location.search).get("next");
      router.push(next && next.startsWith("/") && !next.startsWith("//") ? next : "/conta");
    } catch (error) {
      setServerError(messageFor(error));
      setLoading(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
      {serverError ? (
        <Alert tone="error" title="Não deu pra entrar">
          {serverError}
        </Alert>
      ) : null}

      <Field
        id="email"
        label="E-mail"
        type="email"
        autoComplete="email"
        placeholder="voce@exemplo.com"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        error={emailError}
      />
      <Field
        id="password"
        label="Senha"
        type="password"
        autoComplete="current-password"
        placeholder="Senha"
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        error={passwordError}
      />
      <Link
        href="/esqueci-senha"
        className="-mt-1 self-end text-sm font-semibold text-brand-strong underline-offset-4 hover:underline"
      >
        Esqueci minha senha
      </Link>

      <Button type="submit" loading={loading} className="mt-2">
        Entrar
      </Button>

      <p className="mt-2 text-center text-sm text-muted">
        Não tem conta?{" "}
        <Link href="/cadastro" className="font-semibold text-brand-strong underline-offset-4 hover:underline">
          Crie uma
        </Link>
      </p>
    </form>
  );
}

// O backend manda um code em cada erro, então dá pra explicar o motivo certo.
function messageFor(error: unknown): string {
  if (!(error instanceof ApiError)) return "Erro inesperado. Tenta de novo.";
  if (error.status === 0) return "Sem conexão com o servidor. Confere se o backend tá rodando.";

  switch (error.code) {
    case "INVALID_CREDENTIALS":
      return "E-mail ou senha incorretos.";
    case "EMAIL_NOT_VERIFIED":
      return "Você ainda não confirmou seu e-mail. Dá uma olhada na sua caixa de entrada.";
    case "ACCOUNT_BLOCKED":
      return "Essa conta está bloqueada. Fala com o suporte.";
  }

  if (error.status === 401) return "E-mail ou senha incorretos.";
  return "O servidor falhou. Tenta de novo daqui a pouco.";
}
