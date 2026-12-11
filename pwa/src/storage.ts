import type { Profile } from "./types";

const PROFILE_KEY = "the-poorks-profile";
const GROUPS_KEY = "the-poorks-group-codes";

function createDeviceId(): string {
  return crypto.randomUUID();
}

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
    };
  } catch {
    localStorage.removeItem(PROFILE_KEY);
    return null;
  }
}

export function saveProfile(profile: Profile): void {
  localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
}

export function ensureProfile(nickname: string, anonymous: boolean): Profile {
  const current = loadProfile();
  const profile = {
    deviceId: current?.deviceId ?? createDeviceId(),
    nickname: nickname.trim(),
    anonymous,
  };
  saveProfile(profile);
  return profile;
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
