import type { AuthTokens } from "@/types/identity";

// Guarda os tokens no localStorage pra pessoa continuar logada ao recarregar.
// Pra primeira entrega serve; o ideal depois é cookie httpOnly (o JS não consegue ler).

const KEY = "fuelfinder.session";

export function saveSession(tokens: AuthTokens) {
  try {
    localStorage.setItem(KEY, JSON.stringify(tokens));
  } catch {
    // navegação privada pode bloquear o storage
  }
}

export function getSession(): AuthTokens | null {
  try {
    const raw = localStorage.getItem(KEY);
    return raw ? (JSON.parse(raw) as AuthTokens) : null;
  } catch {
    return null;
  }
}

export function clearSession() {
  try {
    localStorage.removeItem(KEY);
  } catch {}
}
