package com.rankly.app.data.remote

import com.rankly.app.domain.model.AccountProfile
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.result.PostgrestResult
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * RPC dell'account definite in `supabase/schema.sql`. Le password vengono verificate e salvate
 * solo dal database (hash bcrypt): l'app non legge mai la tabella `user_accounts`.
 * Ogni chiamata viaggia sulla sessione anonima Supabase, che il database collega all'account.
 */
class AccountRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    /** Account collegato alla sessione Supabase corrente, oppure null se non è stato effettuato l'accesso. */
    suspend fun currentAccount(): AccountProfile? =
        client.postgrest.rpc("current_account").decodeAccountOrNull()

    /**
     * Crea l'account e lo collega alla sessione corrente. Senza [recoveryCode] il database
     * conserva l'identità della sessione (gruppi e voti già presenti sul dispositivo); con il
     * codice di recupero della versione precedente importa quel profilo.
     */
    suspend fun register(
        nickname: String,
        password: String,
        avatarData: String?,
        recoveryCode: String?
    ): AccountProfile =
        client.postgrest.rpc(
            function = "register_account",
            parameters = buildJsonObject {
                put("p_nickname", nickname)
                put("p_password", password)
                put("p_avatar_data", avatarData)
                put("p_recovery_code", recoveryCode)
            }
        ).decodeAccountOrNull() ?: throw IllegalStateException("Registrazione non riuscita: riprova.")

    /** Collega la sessione all'account; restituisce null se nickname o password non sono corretti. */
    suspend fun login(nickname: String, password: String): AccountProfile? =
        client.postgrest.rpc(
            function = "login_account",
            parameters = buildJsonObject {
                put("p_nickname", nickname)
                put("p_password", password)
            }
        ).decodeAccountOrNull()

    /** Cambia il nickname (univoco): il database lo aggiorna anche nei gruppi e nelle note non anonime. */
    suspend fun updateNickname(nickname: String): AccountProfile =
        client.postgrest.rpc(
            function = "update_account_nickname",
            parameters = buildJsonObject { put("p_nickname", nickname) }
        ).decodeAccountOrNull() ?: throw IllegalStateException(SESSION_EXPIRED)

    /** Aggiorna l'avatar dell'account ([avatarData] null lo rimuove) e lo propaga ai gruppi. */
    suspend fun updateAvatar(avatarData: String?): AccountProfile =
        client.postgrest.rpc(
            function = "update_account_avatar",
            parameters = buildJsonObject { put("p_avatar_data", avatarData) }
        ).decodeAccountOrNull() ?: throw IllegalStateException(SESSION_EXPIRED)

    /** False se la password attuale è errata; in caso di successo le altre sessioni vengono scollegate. */
    suspend fun changePassword(currentPassword: String, newPassword: String): Boolean =
        client.postgrest.rpc(
            function = "change_account_password",
            parameters = buildJsonObject {
                put("p_current_password", currentPassword)
                put("p_new_password", newPassword)
            }
        ).decodeAs<Boolean>()

    /** Scollega la sessione corrente dall'account (le sessioni degli altri dispositivi restano attive). */
    suspend fun logout() {
        client.postgrest.rpc("logout_account")
    }

    /** Le RPC restituiscono `null` (sessione senza account o credenziali errate) oppure il profilo. */
    private fun PostgrestResult.decodeAccountOrNull(): AccountProfile? {
        val element = decodeAs<JsonElement>()
        return if (element is JsonNull) null else json.decodeFromJsonElement(AccountProfile.serializer(), element)
    }

    private companion object {
        const val SESSION_EXPIRED = "La sessione è scaduta: accedi di nuovo."
        val json = Json { ignoreUnknownKeys = true }
    }
}
