import { authRequest, postJson } from "@/lib/api";
import { clearSession, getSession, saveSession } from "@/lib/session";
import type {
  AuthTokens,
  LoginRequest,
  RegisterRequest,
  RegisterResponse,
  UserProfile,
} from "@/types/identity";

// Uma função por endpoint do contexto identity.

export function registerUser(data: RegisterRequest) {
  return postJson<RegisterResponse>("/api/v1/auth/register", data);
}

export function verifyEmail(token: string) {
  return postJson<void>("/api/v1/auth/verify-email", { token });
}

export async function login(data: LoginRequest) {
  const tokens = await postJson<AuthTokens>("/api/v1/auth/login", data);
  saveSession(tokens);
  return tokens;
}

export function getMe() {
  return authRequest<UserProfile>("/api/v1/users/me");
}

// Logout limpa o token local mesmo se o backend falhar, pra pessoa não ficar presa logada.
export async function logout() {
  const session = getSession();
  clearSession();
  if (session) {
    await postJson<void>("/api/v1/auth/logout", { refreshToken: session.refreshToken }).catch(
      () => {},
    );
  }
}

export async function logoutAll() {
  try {
    await authRequest<void>("/api/v1/auth/logout-all", { method: "POST" });
  } finally {
    clearSession();
  }
}
