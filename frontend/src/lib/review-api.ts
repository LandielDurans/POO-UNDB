import { authJson, getJson, getJsonMaybeAuth } from "@/lib/api";
import type { FuelType } from "@/types/fuel";
import type {
  Favorite,
  Ranking,
  RankingCriterion,
  RatingSummary,
  RemovalReason,
  Review,
  ReviewPage,
  ReviewRequest,
} from "@/types/review";

// Avaliações, favoritos e ranking (review-v1.yaml e ranking-v1.yaml).

const station = (id: string) => `/api/v1/stations/${encodeURIComponent(id)}`;

export const listReviews = (stationId: string, page = 0) =>
  getJsonMaybeAuth<ReviewPage>(`${station(stationId)}/reviews?page=${page}&size=10`);
export const getRatingSummary = (stationId: string) =>
  getJson<RatingSummary>(`${station(stationId)}/reviews/summary`);
export const createReview = (stationId: string, data: ReviewRequest) =>
  authJson<Review>("POST", `${station(stationId)}/reviews`, data);
export const editReview = (reviewId: string, data: ReviewRequest) =>
  authJson<Review>("PUT", `/api/v1/reviews/${encodeURIComponent(reviewId)}`, data);
export const deleteReview = (reviewId: string) =>
  authJson<void>("DELETE", `/api/v1/reviews/${encodeURIComponent(reviewId)}`);
export const removeReviewAsAdmin = (reviewId: string, reason: RemovalReason, note?: string) =>
  authJson<void>("POST", `/api/v1/admin/reviews/${encodeURIComponent(reviewId)}/removal`, {
    reason,
    ...(note ? { note } : {}),
  });

export const listFavorites = () => authJson<Favorite[]>("GET", "/api/v1/me/favorites");
export const addFavorite = (stationId: string) =>
  authJson<unknown>("PUT", `/api/v1/me/favorites/${encodeURIComponent(stationId)}`);
export const removeFavorite = (stationId: string) =>
  authJson<void>("DELETE", `/api/v1/me/favorites/${encodeURIComponent(stationId)}`);

export function getRanking(opts: {
  latitude: number;
  longitude: number;
  radiusKm: number;
  criterion: RankingCriterion;
  fuel?: FuelType;
}) {
  const params = new URLSearchParams({
    latitude: String(opts.latitude),
    longitude: String(opts.longitude),
    radiusKm: String(opts.radiusKm),
    criterion: opts.criterion,
    limit: "20",
  });
  if (opts.fuel) params.set("fuel", opts.fuel);
  return authJson<Ranking>("GET", `/api/v1/rankings?${params}`);
}

export const removalLabel: Record<RemovalReason, string> = {
  OFFENSIVE: "Ofensiva",
  SPAM: "Spam",
  FALSE_INFORMATION: "Informação falsa",
  IRRELEVANT: "Irrelevante",
  OTHER: "Outro",
};

export function reviewErrorMessage(code?: string, status?: number, problem?: { nextAllowedAt?: string }) {
  switch (code) {
    case "REVIEW_TOO_SOON":
      return problem?.nextAllowedAt
        ? `Você já avaliou este posto. Pode avaliar de novo a partir de ${new Date(problem.nextAllowedAt).toLocaleString("pt-BR")}.`
        : "Você já avaliou este posto nos últimos 7 dias.";
    case "REVIEW_EDIT_WINDOW_CLOSED": return "Passou o prazo de 3 minutos para editar.";
    case "REVIEW_NOT_OWNED": return "Essa avaliação não é sua.";
    case "REVIEW_NOT_FOUND": return "Avaliação não encontrada.";
    case "REVIEW_MODIFIED": return "A avaliação mudou. Recarregue a página.";
    case "STATION_NOT_FOUND": return "Posto não encontrado.";
    case "ACCESS_DENIED": return "Sem permissão para isso.";
  }
  if (status === 401) return "Entre na sua conta para continuar.";
  if (status === 0) return "Sem conexão com o servidor.";
  if (status === 400) return "Dados inválidos.";
  return "O servidor falhou. Tente de novo.";
}
