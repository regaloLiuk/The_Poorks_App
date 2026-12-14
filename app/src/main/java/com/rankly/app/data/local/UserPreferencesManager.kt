package com.rankly.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rankly.app.domain.model.AccountProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// Il nome del file resta invariato: i dati della versione senza account permettono di
// riconoscere il profilo da conservare alla prima registrazione.
private val Context.dataStore by preferencesDataStore(name = "rankly_user_prefs")

/**
 * Persistenza locale (Jetpack DataStore) dell'account con cui il dispositivo ha effettuato
 * l'accesso: ID account, nickname, avatar, codici dei gruppi e gruppo selezionato.
 * I dati di riferimento restano su Supabase: questa è una cache per l'avvio, svuotata al logout.
 */
class UserPreferencesManager(private val context: Context) {

    companion object {
        // Il nome storico "user_device_id" è conservato: ora contiene l'ID dell'account
        // (user_accounts.user_id), lo stesso salvato nelle colonne device_id su Supabase.
        private val KEY_DEVICE_ID = stringPreferencesKey("user_device_id")
        private val KEY_SIGNED_IN = booleanPreferencesKey("account_signed_in")
        private val KEY_NICKNAME = stringPreferencesKey("local_nickname")
        private val KEY_AVATAR_URI = stringPreferencesKey("local_avatar_uri")
        private val KEY_JOINED_GROUP_CODES = stringSetPreferencesKey("joined_group_codes")
        private val KEY_SELECTED_GROUP_CODE = stringPreferencesKey("selected_group_code")
    }

    /** ID dell'account con cui il dispositivo ha effettuato l'accesso, oppure null. */
    suspend fun getAccountUserId(): String? {
        val prefs = context.dataStore.data.first()
        return prefs[KEY_DEVICE_ID]?.takeIf { prefs[KEY_SIGNED_IN] == true && it.isNotBlank() }
    }

    /**
     * True se sul dispositivo restano identità e gruppi della versione senza account: la prima
     * registrazione dalla stessa sessione Supabase li conserva.
     */
    suspend fun hasLegacyProfile(): Boolean {
        val prefs = context.dataStore.data.first()
        return prefs[KEY_SIGNED_IN] != true &&
            (!prefs[KEY_DEVICE_ID].isNullOrBlank() || !prefs[KEY_JOINED_GROUP_CODES].isNullOrEmpty())
    }

    /**
     * Salva l'account dopo registrazione o accesso. I gruppi salvati appartengono all'identità
     * precedente: se l'account è diverso vengono rimossi (quelli dell'account arrivano dal server).
     */
    suspend fun saveAccount(account: AccountProfile) {
        context.dataStore.edit { prefs ->
            if (prefs[KEY_DEVICE_ID] != account.userId) {
                prefs.remove(KEY_JOINED_GROUP_CODES)
                prefs.remove(KEY_SELECTED_GROUP_CODE)
            }
            prefs[KEY_DEVICE_ID] = account.userId
            prefs[KEY_SIGNED_IN] = true
            prefs[KEY_NICKNAME] = account.nickname
            prefs[KEY_AVATAR_URI] = account.avatarData.orEmpty()
        }
    }

    /** Logout: rimuove dal dispositivo account, profilo e gruppi salvati. */
    suspend fun clearAccount() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_DEVICE_ID)
            prefs.remove(KEY_SIGNED_IN)
            prefs.remove(KEY_NICKNAME)
            prefs.remove(KEY_AVATAR_URI)
            prefs.remove(KEY_JOINED_GROUP_CODES)
            prefs.remove(KEY_SELECTED_GROUP_CODE)
        }
    }

    /** Nickname dell'account (o della versione senza account, usato come proposta alla registrazione). */
    val nicknameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_NICKNAME].orEmpty()
    }

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { it[KEY_NICKNAME] = nickname.trim() }
    }

    /** Avatar dell'account salvato come miniatura JPEG in formato data URI (vedi [ImageCodec]). */
    val avatarUriFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_AVATAR_URI].orEmpty()
    }

    suspend fun setAvatarUri(uri: String) {
        context.dataStore.edit { it[KEY_AVATAR_URI] = uri.trim() }
    }

    val joinedGroupCodesFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_JOINED_GROUP_CODES] ?: emptySet()
    }

    suspend fun addGroupCode(inviteCode: String) {
        val code = inviteCode.uppercase().trim()
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_JOINED_GROUP_CODES] ?: emptySet()
            prefs[KEY_JOINED_GROUP_CODES] = current + code
        }
    }

    /**
     * Allinea la copia locale all'elenco dei gruppi dell'account letto da Supabase (i gruppi
     * lasciati da un altro dispositivo spariscono anche qui). Il gruppo selezionato resta se presente.
     */
    suspend fun replaceGroupCodes(inviteCodes: Collection<String>) {
        val codes = inviteCodes.map { it.uppercase().trim() }.filter { it.isNotBlank() }.toSet()
        context.dataStore.edit { prefs ->
            prefs[KEY_JOINED_GROUP_CODES] = codes
            if (prefs[KEY_SELECTED_GROUP_CODE] !in codes) prefs.remove(KEY_SELECTED_GROUP_CODE)
        }
    }

    suspend fun removeGroupCode(inviteCode: String) {
        val code = inviteCode.uppercase().trim()
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_JOINED_GROUP_CODES] ?: emptySet()
            prefs[KEY_JOINED_GROUP_CODES] = current - code
            if (prefs[KEY_SELECTED_GROUP_CODE] == code) prefs.remove(KEY_SELECTED_GROUP_CODE)
        }
    }

    /** Ultimo gruppo aperto in Dashboard: viene ripristinato al riavvio dell'app. */
    val selectedGroupCodeFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_SELECTED_GROUP_CODE]
    }

    suspend fun setSelectedGroupCode(inviteCode: String) {
        context.dataStore.edit { it[KEY_SELECTED_GROUP_CODE] = inviteCode.uppercase().trim() }
    }
}
