package com.rankly.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// Il nome del file resta invariato per conservare identità e gruppi delle installazioni esistenti.
private val Context.dataStore by preferencesDataStore(name = "rankly_user_prefs")

/**
 * Persistenza locale (Jetpack DataStore) dell'architettura Zero-Login:
 * UUID del dispositivo, nickname, avatar, codici dei gruppi salvati e gruppo selezionato.
 */
class UserPreferencesManager(private val context: Context) {

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("user_device_id")
        private val KEY_NICKNAME = stringPreferencesKey("local_nickname")
        private val KEY_AVATAR_URI = stringPreferencesKey("local_avatar_uri")
        private val KEY_JOINED_GROUP_CODES = stringSetPreferencesKey("joined_group_codes")
        private val KEY_SELECTED_GROUP_CODE = stringPreferencesKey("selected_group_code")
    }

    suspend fun getDeviceId(): String? =
        context.dataStore.data.first()[KEY_DEVICE_ID]?.takeIf { it.isNotBlank() }

    /** Conserva l'UUID verificato dalla sessione anonima Supabase. */
    suspend fun setDeviceId(deviceId: String) {
        require(deviceId.isNotBlank()) { "L'identità Supabase non può essere vuota." }
        context.dataStore.edit { it[KEY_DEVICE_ID] = deviceId }
    }

    val nicknameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_NICKNAME].orEmpty()
    }

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { it[KEY_NICKNAME] = nickname.trim() }
    }

    /** Avatar locale salvato come miniatura JPEG in formato data URI (vedi [ImageCodec]). */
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
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_JOINED_GROUP_CODES] ?: emptySet()
            prefs[KEY_JOINED_GROUP_CODES] = current + inviteCode.uppercase().trim()
        }
    }

    suspend fun replaceGroupCodes(inviteCodes: Collection<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_JOINED_GROUP_CODES] = inviteCodes
                .map { it.uppercase().trim() }
                .filter { it.isNotBlank() }
                .toSet()
            prefs.remove(KEY_SELECTED_GROUP_CODE)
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

    suspend fun clearSelectedGroupCode() {
        context.dataStore.edit { it.remove(KEY_SELECTED_GROUP_CODE) }
    }
}
