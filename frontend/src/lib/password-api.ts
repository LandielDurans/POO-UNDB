import { postJson } from "@/lib/api";

// Recuperação de senha (identity-v1.yaml, /auth/password-reset). As duas rotas são públicas.

// Sempre responde 202, tenha ou não conta com esse e-mail (não revela quem está cadastrado).
export function requestPasswordReset(email: string) {
  return postJson<void>("/api/v1/auth/password-reset", { email });
}

// Troca a senha com o token do link do e-mail. Encerra todas as sessões da conta.
export function confirmPasswordReset(token: string, newPassword: string) {
  return postJson<void>("/api/v1/auth/password-reset/confirm", { token, newPassword });
}
