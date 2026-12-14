/**
 * Regole dell'account (nickname univoco + password), allineate a supabase/schema.sql e ad
 * AccountRules.kt dell'app Android. Il database resta il controllo definitivo.
 */
export const MIN_PASSWORD_LENGTH = 8;
export const MAX_PASSWORD_LENGTH = 64;
export const MAX_NICKNAME_LENGTH = 30;
export const NICKNAME_HINT = "Da 3 a 30 caratteri: lettere, numeri, punto, trattino o underscore.";

const NICKNAME_PATTERN = /^[A-Za-z0-9._-]{3,30}$/;

export function validateNickname(nickname: string): string | null {
  const clean = nickname.trim();
  if (!clean) return "Inserisci il nickname.";
  if (!NICKNAME_PATTERN.test(clean)) return `Nickname non valido. ${NICKNAME_HINT}`;
  return null;
}

export function validatePassword(password: string, confirmation: string): string | null {
  if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
    return `La password deve avere da ${MIN_PASSWORD_LENGTH} a ${MAX_PASSWORD_LENGTH} caratteri.`;
  }
  if (!password.trim()) return "La password non può contenere solo spazi.";
  if (password !== confirmation) return "Le password non coincidono.";
  return null;
}

/** Filtra il nickname digitato; propone anche un nickname dal nome della versione senza account. */
export function sanitizeNickname(value: string): string {
  return value.replace(/[^A-Za-z0-9._-]/g, "").slice(0, MAX_NICKNAME_LENGTH);
}
