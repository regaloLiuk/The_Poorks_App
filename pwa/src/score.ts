import type { Bonus, Group, Rating } from "./types";

export function baseScore(scores: number[], categoryCount: number, scoreMax: number): number {
  return scores.slice(0, categoryCount).reduce((total, score) => total + Math.min(score, scoreMax), 0);
}

export function bonusPoints(indices: number[], bonuses: Bonus[]): number {
  return [...new Set(indices)]
    .filter((index) => index >= 0 && index < bonuses.length)
    .reduce((total, index) => total + Math.max(0, bonuses[index].value), 0);
}

export function totalScore(rating: Rating, group: Group): number {
  return baseScore(rating.scores, group.categories.length, group.score_max)
    + bonusPoints(rating.awarded_bonuses, group.bonuses);
}

export function formatScore(value: number): string {
  return new Intl.NumberFormat("it-IT", { maximumFractionDigits: 1 }).format(value);
}
