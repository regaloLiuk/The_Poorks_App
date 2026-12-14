import type { AccountProfile, Profile } from "./types";

const PROFILE_KEY = "the-poorks-profile";
const GROUPS_KEY = "the-poorks-group-codes";

/** Profilo salvato nel browser: account attivo oppure profilo della versione senza account. */
export function loadProfile(): Profile | null {
  const raw = localStorage.getItem(PROFILE_KEY);
  if (!raw) return null;

  try {
    const profile = JSON.parse(raw) as Partial<Profile>;
    if (!profile.deviceId || typeof profile.nickname !== "string") return null;
    return {
      deviceId: profile.deviceId,
      nickname: profile.nickname,
      anonymous: profile.anonymous === true,
      account: profile.account === true,
    };
  } catch {
    localStorage.removeItem(PROFILE_KEY);
    return null;
  }
}

export function saveProfile(profile: Profile): void {
  localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
}

/**
 * Salva l'account dopo registrazione o accesso. I gruppi salvati appartengono all'identità
 * precedente: se l'account è diverso vengono rimossi (quelli dell'account arrivano da Supabase).
 */
export function saveAccountProfile(account: AccountProfile): Profile {
  const previous = loadProfile();
  const sameIdentity = previous?.deviceId === account.user_id;
  if (!sameIdentity) localStorage.removeItem(GROUPS_KEY);
  const profile: Profile = {
    deviceId: account.user_id,
    nickname: account.nickname,
    anonymous: sameIdentity && previous?.anonymous === true,
    account: true,
  };
  saveProfile(profile);
  return profile;
}

/** Logout: rimuove profilo e gruppi salvati nel browser. */
export function clearAccountProfile(): void {
  localStorage.removeItem(PROFILE_KEY);
  localStorage.removeItem(GROUPS_KEY);
}

export function loadGroupCodes(): string[] {
  try {
    const value = JSON.parse(localStorage.getItem(GROUPS_KEY) ?? "[]") as unknown;
    return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : [];
  } catch {
    return [];
  }
}

export function addGroupCode(code: string): void {
  const normalized = code.trim().toUpperCase();
  const codes = new Set(loadGroupCodes());
  codes.add(normalized);
  localStorage.setItem(GROUPS_KEY, JSON.stringify([...codes]));
}

/** Allinea i codici salvati ai gruppi dell'account letti da Supabase. */
export function replaceGroupCodes(codes: string[]): void {
  const normalized = new Set(codes.map((code) => code.trim().toUpperCase()).filter(Boolean));
  localStorage.setItem(GROUPS_KEY, JSON.stringify([...normalized]));
}
