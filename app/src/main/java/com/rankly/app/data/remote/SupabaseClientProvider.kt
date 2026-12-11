package com.rankly.app.data.remote

import com.rankly.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.signInAnonymously
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime

/**
 * Singleton che inizializza il client Supabase leggendo URL e Anon Key da [BuildConfig].
 */
object SupabaseClientProvider {

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
                BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    fun requireClient(): SupabaseClient {
        check(isConfigured) {
            "Configura SUPABASE_URL e SUPABASE_ANON_KEY in local.properties per usare Rankly."
        }
        return client
    }

    /**
     * Garantisce una sessione anonima verificata da Supabase e restituisce il relativo UUID.
     * Questo valore, e non un UUID locale generato dall'app, deve essere usato come device_id
     * nelle righe del database affinché le policy RLS possano verificare l'identità.
     */
    suspend fun requireAuthenticatedDeviceId(): String {
        val supabase = requireClient()
        if (supabase.auth.currentSessionOrNull() == null) {
            supabase.auth.signInAnonymously()
        }
        return requireNotNull(supabase.auth.currentUserOrNull()?.id) {
            "Supabase non ha restituito l'identità della sessione anonima."
        }
    }

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY
        ) {
            install(Auth)
            install(Postgrest)
            install(Realtime)
        }
    }
}
