// Tipos espelhados do contrato docs/openapi/identity-v1.yaml.
// Se o contrato mudar, estes tipos mudam junto.

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface RegisterResponse {
  userId: string;
  status: "PENDING_VERIFICATION";
}

export interface VerifyEmailRequest {
  token: string;
}

// Formato de erro RFC 9457 (Problem Details) devolvido pelo backend.
export interface LoginRequest {
  email: string;
  password: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

export interface AuthTokens {
  tokenType: "Bearer";
  accessToken: string;
  expiresIn: number;
  accessTokenExpiresAt: string;
  refreshToken: string;
  refreshTokenExpiresAt: string;
}

export type UserRole = "USER" | "STATION_MANAGER" | "ADMIN" | "SUPER_ADMIN";

export interface UserProfile {
  id: string;
  name: string;
  email: string;
  roles: UserRole[];
  status: "ACTIVE";
}

// Formato de erro RFC 9457 (Problem Details) devolvido pelo backend.
// code: INVALID_CREDENTIALS, EMAIL_NOT_VERIFIED, ACCOUNT_BLOCKED...
export interface Problem {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  code?: string;
}
