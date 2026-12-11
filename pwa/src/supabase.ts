import { createClient } from "@supabase/supabase-js";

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

export async function ensureAuthenticatedDeviceId(): Promise<string> {
  const client = requireSupabase();
  const session = await client.auth.getSession();
  let user = session.data.session?.user ?? null;

  if (!user) {
    const result = await client.auth.signInAnonymously();
    if (result.error) throw result.error;
    user = result.data.user;
  }

  if (!user) {
    throw new Error("Supabase non ha restituito l'identità della sessione anonima.");
  }

  return user.id;
}
