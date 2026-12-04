package com.rankly.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "rankly_user_prefs")

/**
 * Gestisce la persistenza locale tramite Jetpack DataStore per l'architettura Zero-Login.
 * Salva l'UUID univoco del dispositivo, il nickname locale e i codici invito dei gruppi salvati.
 */
class UserPreferencesManager(private val context: Context) {

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("user_device_id")
        private val KEY_NICKNAME = stringPreferencesKey("local_nickname")
        private val KEY_AVATAR_URI = stringPreferencesKey("local_avatar_uri")
        private val KEY_JOINED_GROUP_CODES = stringSetPreferencesKey("joined_group_codes")
    }

    /**
     * Recupera o genera al primo avvio l'ID univoco associato a questa installazione.
     */
    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.dataStore.data.first()
        val existingId = prefs[KEY_DEVICE_ID]
        if (!existingId.isNullOrBlank()) return existingId

        val newId = UUID.randomUUID().toString()
        context.dataStore.edit { it[KEY_DEVICE_ID] = newId }
        return newId
    }

    val nicknameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_NICKNAME] ?: ""
    }

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { it[KEY_NICKNAME] = nickname.trim() }
    }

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

    suspend fun removeGroupCode(inviteCode: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_JOINED_GROUP_CODES] ?: emptySet()
            prefs[KEY_JOINED_GROUP_CODES] = current - inviteCode.uppercase().trim()
        }
    }
}
