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
     * Unisce le righe di `group_members` con gli account che hanno votato e con
     * l'Amministratore, che è sempre presente.
     * Il flag [GroupMember.isAdmin] deriva sempre da `owner_user_id`, quindi
     * l'Amministratore non perde il badge quando vota.
     */
    fun resolve(
        group: FriendGroup,
        memberships: List<GroupMembership>,
        ratings: List<Rating>
    ): List<GroupMember> {
        val adminId = group.ownerUserId
        val members = linkedMapOf<String, GroupMember>()
        memberships.forEach { row ->
            members[row.userId] = GroupMember(
                userId = row.userId,
                displayName = displayName(row.nickname, row.userId == adminId),
                avatar = row.avatarData?.takeIf { it.isNotBlank() },
                isAdmin = row.userId == adminId
            )
        }
        // Per ogni account senza riga membro conta lo stato del voto più recente.
        ratings.sortedByDescending { it.updatedAt.orEmpty() }.forEach { rating ->
            if (rating.userId !in members) {
                members[rating.userId] = GroupMember(
                    userId = rating.userId,
                    displayName = if (rating.isAnonymous) ANONYMOUS_NAME else displayName(
                        rating.authorNickname,
                        rating.userId == adminId
                    ),
                    isAdmin = rating.userId == adminId
                )
            }
        }
        if (adminId.isNotBlank() && adminId !in members) {
            members[adminId] = GroupMember(userId = adminId, displayName = ADMIN_FALLBACK_NAME, isAdmin = true)
        }
        return members.values.sortedWith(
            compareByDescending<GroupMember> { it.isAdmin }
                .thenBy { it.displayName.lowercase() }
        )
    }

    /** Nome pubblico: "Utente Anonimo" se anonimo, altrimenti il nickname o un fallback neutro. */
    fun displayName(nickname: String?, isAdmin: Boolean): String = when {
        !nickname.isNullOrBlank() -> nickname.trim()
        isAdmin -> ADMIN_FALLBACK_NAME
        else -> MEMBER_FALLBACK_NAME
    }

    /** Autore mostrato nel Social Notes Wall. */
    fun noteAuthor(rating: Rating): String =
        if (rating.isAnonymous) ANONYMOUS_NAME else displayName(rating.authorNickname, isAdmin = false)
}
