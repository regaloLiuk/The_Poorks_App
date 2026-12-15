package com.rankly.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Profilo pubblico dell'account restituito dalle RPC Supabase (`register_account`,
 * `login_account`, `current_account`, ...). L'hash della password non lascia mai il database.
 *
 * [userId] è l'identità stabile salvata nelle colonne `owner_user_id`, `user_id` e
 * `created_by_user_id`:
 * è la stessa su app Android e PWA, quindi ruoli e voti seguono l'utente su ogni dispositivo.
 */
@Serializable
data class AccountProfile(
    @SerialName("user_id") val userId: String,
    val nickname: String,
    @SerialName("avatar_data") val avatarData: String? = null
)
