// Tipos espelhados do contrato docs/openapi/review-v1.yaml e ranking-v1.yaml.
import type { OperatingStatus } from "@/types/station";

export interface ReviewScores {
  service: number;
  cleanliness: number;
  fuelQuality: number;
  price: number;
}

export interface ReviewRequest extends ReviewScores {
  comment: string | null;
}

export interface Review {
  id: string;
  stationId: string;
  scores: ReviewScores;
  overall: number;
  comment: string | null;
  createdAt: string;
  updatedAt: string;
  mine: boolean;
  editableUntil: string | null;
}

export interface ReviewPage {
  items: Review[];
  page: number;
  size: number;
  total: number;
}

export interface RatingSummary {
  stationId: string;
  count: number;
  averageRating: number | null;
  service: number | null;
  cleanliness: number | null;
  fuelQuality: number | null;
  price: number | null;
}

export type RemovalReason = "OFFENSIVE" | "SPAM" | "FALSE_INFORMATION" | "IRRELEVANT" | "OTHER";

export interface Favorite {
  stationId: string;
  name: string;
  brand: string | null;
  address: { street: string; city: string; state: string };
  location: { latitude: number; longitude: number };
  operatingStatus: OperatingStatus;
  addedAt: string;
}

export type RankingCriterion = "CHEAPEST" | "NEAREST" | "BEST_VALUE";

export interface RankingItem {
  position: number;
  station: {
    id: string;
    name: string;
    brand: string | null;
    address: { street: string; city: string; state: string };
    location: { latitude: number; longitude: number };
    operatingStatus: OperatingStatus;
  };
  distanceMeters: number;
  priceInfo: "COMPLETE" | "PARTIAL" | "MISSING";
  price: number | null;
  relativePrice: number | null;
  prices: { fuel: string; price: number; stale: boolean; available: boolean }[];
  averageRating: number | null;
  score: number | null;
}

export interface Ranking {
  criterion: RankingCriterion;
  fuel: string | null;
  items: RankingItem[];
}
