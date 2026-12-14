import { createClient, type Session } from "@supabase/supabase-js";

const url = import.meta.env.VITE_SUPABASE_URL as string | undefined;
const anonKey = import.meta.env.VITE_SUPABASE_ANON_KEY as string | undefined;

export const isConfigured = Boolean(url && anonKey);

export const supabase = isConfigured
  ? createClient(url!, anonKey!, {
      auth: {
        persistSession: true,
        autoRefreshToken: false,
        detectSessionInUrl: false,
      },
    })
  : null;

export function requireSupabase() {
  if (!supabase) {
    throw new Error("Configurazione Supabase mancante.");
  }
  return supabase;
}

/** Sessione Supabase salvata nel browser (null se assente); gli errori di rete vengono propagati. */
export async function currentSession(): Promise<Session | null> {
  const { data, error } = await requireSupabase().auth.getSession();
  if (error) throw error;
  return data.session;
}

/**
 * Sessione usata come trasporto per registrazione e accesso: riusa quella salvata (che può
 * contenere i gruppi della versione senza account, conservati dalla registrazione) o ne crea una anonima.
 */
export async function ensureSession(): Promise<void> {
  if (await currentSession()) return;
  const { error } = await requireSupabase().auth.signInAnonymously();
  if (error) throw error;
}

/** Chiude la sessione del browser; l'account è già stato scollegato da logout_account. */
export async function signOut(): Promise<void> {
  await requireSupabase().auth.signOut({ scope: "local" });
}
