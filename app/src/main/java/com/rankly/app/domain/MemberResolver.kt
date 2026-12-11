package com.rankly.app.domain

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.Rating

/**
 * Ricava i partecipanti di un gruppo e applica le regole di anonimato della skill `rating-engine`.
 */
object MemberResolver {
    const val ANONYMOUS_NAME = "Utente Anonimo"
    const val MEMBER_FALLBACK_NAME = "Membro del gruppo"
    const val ADMIN_FALLBACK_NAME = "Amministratore"

    /**
     * Unisce le righe di `group_members` con i dispositivi che hanno votato (per i dati
     * precedenti alla tabella membri) e con l'Amministratore, che è sempre presente.
     * Il flag [GroupMember.isAdmin] deriva sempre da `created_by_device_id`, quindi
     * l'Amministratore non perde il badge quando vota.
     */
    fun resolve(
        group: FriendGroup,
        memberships: List<GroupMembership>,
        ratings: List<Rating>
    ): List<GroupMember> {
        val adminId = group.createdByDeviceId
        val members = linkedMapOf<String, GroupMember>()
        memberships.forEach { row ->
            members[row.deviceId] = GroupMember(
                deviceId = row.deviceId,
                displayName = displayName(row.isAnonymous, row.nickname, row.deviceId == adminId),
                avatar = row.avatarData?.takeIf { !row.isAnonymous && it.isNotBlank() },
                isAdmin = row.deviceId == adminId,
                isAnonymous = row.isAnonymous
            )
        }
        // Per ogni dispositivo senza riga membro conta lo stato del voto più recente.
        ratings.sortedByDescending { it.updatedAt.orEmpty() }.forEach { rating ->
            if (rating.deviceId !in members) {
                members[rating.deviceId] = GroupMember(
                    deviceId = rating.deviceId,
                    displayName = displayName(rating.isAnonymous, rating.authorNickname, rating.deviceId == adminId),
                    isAdmin = rating.deviceId == adminId,
                    isAnonymous = rating.isAnonymous
                )
            }
        }
        if (adminId.isNotBlank() && adminId !in members) {
            members[adminId] = GroupMember(deviceId = adminId, displayName = ADMIN_FALLBACK_NAME, isAdmin = true)
        }
        return members.values.sortedWith(
            compareByDescending<GroupMember> { it.isAdmin }
                .thenBy { it.isAnonymous }
                .thenBy { it.displayName.lowercase() }
        )
    }

    /** Nome pubblico: "Utente Anonimo" se anonimo, altrimenti il nickname o un fallback neutro. */
    fun displayName(isAnonymous: Boolean, nickname: String?, isAdmin: Boolean): String = when {
        isAnonymous -> ANONYMOUS_NAME
        !nickname.isNullOrBlank() -> nickname.trim()
        isAdmin -> ADMIN_FALLBACK_NAME
        else -> MEMBER_FALLBACK_NAME
    }

    /** Autore mostrato nel Social Notes Wall. */
    fun noteAuthor(rating: Rating): String =
        displayName(rating.isAnonymous, rating.authorNickname, isAdmin = false)
}
