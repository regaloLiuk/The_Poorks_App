export interface Bonus {
  name: string;
  value: number;
}

export interface Group {
  id: string;
  invite_code: string;
  name: string;
  owner_user_id: string;
  subject_type: "REAL" | "FICTIONAL";
  allow_anonymous_ratings: boolean;
  count_anonymous_in_results: boolean;
  categories: string[];
  bonuses: Bonus[];
  score_max: number;
  score_step: number;
  logo_uri: string | null;
  comments_enabled: boolean;
  created_at: string;
}

export interface Subject {
  id: string;
  group_id: string;
  name: string;
  subtitle: string | null;
  subject_type: "REAL" | "FICTIONAL";
  avatar_data: string | null;
  source_url: string | null;
  created_by_user_id: string;
  created_at: string;
}

export interface Rating {
  id: string;
  subject_instance_id: string;
  user_id: string;
  author_nickname: string | null;
  is_anonymous: boolean;
  scores: number[];
  awarded_bonuses: number[];
  note: string | null;
  updated_at: string;
}

export interface Member {
  group_id: string;
  user_id: string;
  nickname: string | null;
  avatar_data: string | null;
  joined_at: string;
  updated_at: string;
}

export interface Profile {
  /** ID dell'account (user_accounts.user_id). */
  userId: string;
  /** Nickname univoco dell'account. */
  nickname: string;
  /** false per i profili salvati dalla versione senza account. */
  account: boolean;
}

/** Profilo pubblico restituito dalle RPC dell'account (mai l'hash della password). */
export interface AccountProfile {
  user_id: string;
  nickname: string;
  avatar_data: string | null;
}
