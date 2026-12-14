export interface Bonus {
  name: string;
  value: number;
}

export interface Group {
  id: string;
  invite_code: string;
  name: string;
  created_by_device_id: string;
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
  created_by_device_id: string;
  created_at: string;
}

export interface Rating {
  id: string;
  subject_instance_id: string;
  device_id: string;
  author_nickname: string | null;
  is_anonymous: boolean;
  scores: number[];
  awarded_bonuses: number[];
  note: string | null;
  updated_at: string;
}

export interface Member {
  group_id: string;
  device_id: string;
  nickname: string | null;
  avatar_data: string | null;
  is_anonymous: boolean;
  joined_at: string;
  updated_at: string;
}

export interface Profile {
  /** ID dell'account (user_accounts.user_id): è il valore delle colonne device_id su Supabase. */
  deviceId: string;
  /** Nickname univoco dell'account. */
  nickname: string;
  /** Preferenza locale: partecipazione e voti anonimi di default. */
  anonymous: boolean;
  /** false per i profili salvati dalla versione senza account. */
  account: boolean;
}

/** Profilo pubblico restituito dalle RPC dell'account (mai l'hash della password). */
export interface AccountProfile {
  user_id: string;
  nickname: string;
  avatar_data: string | null;
}
