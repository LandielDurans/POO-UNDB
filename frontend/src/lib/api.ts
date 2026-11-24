import { clearSession, getSession, saveSession } from "@/lib/session";
import type { AuthTokens, Problem } from "@/types/identity";

// Erro da API com status HTTP, para a tela decidir a mensagem certa.
export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly problem?: Problem,
  ) {
    super(problem?.detail ?? problem?.title ?? `Erro HTTP ${status}`);
  }

  get code() {
    return this.problem?.code;
  }
}

async function request<T>(path: string, init: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, init);
  } catch {
    // Falha de rede: backend fora do ar ou sem conexão.
    throw new ApiError(0);
  }

  if (!response.ok) {
    const problem = await response.json().catch(() => undefined);
    throw new ApiError(response.status, problem);
  }

  // Respostas sem corpo (204, e 202 do pedido de nova senha) devolvem undefined.
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export function getJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  return request<T>(path, { signal });
}

// GET público que manda o token quando a pessoa está logada (ex.: marca "mine" nas avaliações).
export function getJsonMaybeAuth<T>(path: string): Promise<T> {
  return getSession() ? authRequest<T>(path).catch(() => request<T>(path, {})) : request<T>(path, {});
}

// POST com JSON. Respostas sem corpo (204) devolvem undefined.
export function postJson<T>(path: string, body: unknown): Promise<T> {
  return request<T>(path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

export function authPostJson<T>(path: string, body: unknown): Promise<T> {
  return authRequest<T>(path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

// Rota protegida com qualquer método; body opcional vai como JSON.
export function authJson<T>(method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE", path: string, body?: unknown): Promise<T> {
  return authRequest<T>(path, {
    method,
    ...(body === undefined
      ? {}
      : { headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }),
  });
}

// Chamada de rota protegida: manda o access token no header.
// Se der 401 (token de 15 min venceu), renova com o refresh token e tenta de novo uma vez.
export async function authRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const session = getSession();
  if (!session) throw new ApiError(401);

  try {
    return await request<T>(path, withToken(init, session.accessToken));
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;

    const renewed = await refresh(session.refreshToken);
    return request<T>(path, withToken(init, renewed.accessToken));
  }
}

// O refresh token só pode ser usado uma vez. Se duas chamadas derem 401 juntas,
// as duas esperam o mesmo refresh em vez de mandar o token repetido.
let refreshing: Promise<AuthTokens> | null = null;

function refresh(refreshToken: string): Promise<AuthTokens> {
  refreshing ??= postJson<AuthTokens>("/api/v1/auth/refresh", { refreshToken })
    .then((tokens) => {
      saveSession(tokens);
      return tokens;
    })
    .catch((error) => {
      // refresh inválido ou vencido: a sessão acabou, precisa logar de novo
      clearSession();
      throw error;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

function withToken(init: RequestInit, accessToken: string): RequestInit {
  return {
    ...init,
    headers: { ...init.headers, Authorization: `Bearer ${accessToken}` },
  };
}
