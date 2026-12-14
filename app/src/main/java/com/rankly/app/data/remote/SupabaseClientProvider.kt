package com.rankly.app.data.remote

import com.rankly.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.signInAnonymously
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Stato della sessione Supabase salvata sul dispositivo (usata solo come trasporto per le RPC). */
enum class StoredSession {
    /** Sessione valida: il database sa se è collegata a un account. */
    PRESENT,

    /** Nessuna sessione: serve registrarsi o accedere. */
    ABSENT,

    /** Sessione salvata ma non aggiornabile in questo momento (rete assente): non va sostituita. */
    UNREACHABLE
}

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
     * Stato della sessione salvata. La sessione viene caricata dallo storage in modo asincrono:
     * senza attendere l'inizializzazione, all'avvio risulterebbe assente anche quando esiste.
     */
    suspend fun storedSession(): StoredSession {
        val auth = requireClient().auth
        auth.awaitInitialization()
        return when (auth.sessionStatus.value) {
            is SessionStatus.Authenticated -> StoredSession.PRESENT
            // Il plugin continua a riprovare il refresh in background: sostituire ora la sessione
            // creerebbe un conflitto quando la rete torna disponibile.
            is SessionStatus.RefreshFailure -> StoredSession.UNREACHABLE
            else -> StoredSession.ABSENT
        }
    }

    /**
     * Garantisce una sessione per registrazione e accesso: riusa quella salvata (che può contenere
     * l'identità della versione senza account, conservata dalla registrazione) o ne crea una anonima.
     */
    suspend fun ensureSession() {
        when (storedSession()) {
            StoredSession.PRESENT -> Unit
            StoredSession.UNREACHABLE -> throw IOException("Supabase non raggiungibile.")
            StoredSession.ABSENT -> requireClient().auth.signInAnonymously()
        }
    }

    /** Chiude la sessione Supabase: la copia locale viene eliminata anche se il server non risponde. */
    suspend fun signOut() {
        val auth = requireClient().auth
        try {
            auth.signOut()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            auth.clearSession()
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
