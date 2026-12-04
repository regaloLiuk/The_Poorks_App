package com.rankly.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Tipologia di soggetto valutabile: personaggio pubblico reale o personaggio di fantasia.
 */
@Serializable
enum class SubjectType {
    REAL,
    FICTIONAL
}

/**
 * Rappresenta un'istanza di soggetto valutabile.
 * Se [groupId] è null, il soggetto appartiene esclusivamente alla classifica personale.
 * Se [groupId] è valorizzato, le etichette [cat1Label], [cat2Label] e [bonusLabel]
 * sono fissate dal creatore e rimangono immutabili per tutti i votanti del gruppo.
 */
@Serializable
data class SubjectInstance(
    val id: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    val name: String,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("cat1_label") val cat1Label: String,
    @SerialName("cat2_label") val cat2Label: String,
    @SerialName("bonus_label") val bonusLabel: String = "Bonus",
    @SerialName("created_by_device_id") val createdByDeviceId: String,
    @SerialName("created_at") val createdAt: String? = null
)

/**
 * Singola valutazione espressa da un dispositivo su un [SubjectInstance].
 * Il punteggio totale è calcolato come: cat1Score + cat2Score + (if (hasBonus) 1.0 else 0.0).
 */
@Serializable
data class Rating(
    val id: String? = null,
    @SerialName("subject_instance_id") val subjectInstanceId: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("author_nickname") val authorNickname: String? = null,
    @SerialName("is_anonymous") val isAnonymous: Boolean = false,
    @SerialName("cat1_score") val cat1Score: Double,
    @SerialName("cat2_score") val cat2Score: Double,
    @SerialName("has_bonus") val hasBonus: Boolean = false,
    val note: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    /**
     * Calcola il punteggio complessivo su scala 0.0 - 11.0 (10 + punto bonus/lode).
     */
    val totalScore: Double
        get() = cat1Score.coerceIn(0.0, 5.0) +
                cat2Score.coerceIn(0.0, 5.0) +
                if (hasBonus) 1.0 else 0.0
}

/**
 * Rappresenta un gruppo condiviso tra amici accessibile tramite [inviteCode].
 */
@Serializable
data class FriendGroup(
    val id: String? = null,
    @SerialName("invite_code") val inviteCode: String,
    val name: String,
    @SerialName("created_by_device_id") val createdByDeviceId: String,
    @SerialName("cat1_label") val cat1Label: String = "Categoria 1",
    @SerialName("cat2_label") val cat2Label: String = "Categoria 2",
    @SerialName("bonus_label") val bonusLabel: String = "Bonus",
    @SerialName("scale_max") val scaleMax: Double = 11.0,
    @SerialName("logo_uri") val logoUri: String? = null,
    @SerialName("comments_enabled") val commentsEnabled: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null
)

/**
 * Stato del form di valutazione:
 * - [Create]: creazione di un nuovo soggetto con etichette libere.
 * - [Contribute]: aggiunta del proprio voto a un soggetto esistente (etichette bloccate).
 */
sealed interface RatingFormMode {
    data object Create : RatingFormMode
    data class Contribute(val existingSubject: SubjectInstance) : RatingFormMode
}

@Serializable
data class GroupLeaderboardEntry(
    @SerialName("subject_instance_id") val subjectInstanceId: String,
    @SerialName("group_id") val groupId: String,
    val name: String,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("cat1_label") val cat1Label: String,
    @SerialName("cat2_label") val cat2Label: String,
    @SerialName("bonus_label") val bonusLabel: String,
    @SerialName("total_votes") val totalVotes: Int,
    @SerialName("avg_cat1") val avgCat1: Double? = null,
    @SerialName("avg_cat2") val avgCat2: Double? = null,
    @SerialName("avg_total_score") val avgTotalScore: Double? = null,
    @SerialName("bonus_percentage") val bonusPercentage: Double? = null
)

@Serializable
data class GroupInsert(
    @SerialName("invite_code") val inviteCode: String,
    val name: String,
    @SerialName("created_by_device_id") val createdByDeviceId: String,
    @SerialName("cat1_label") val cat1Label: String,
    @SerialName("cat2_label") val cat2Label: String,
    @SerialName("bonus_label") val bonusLabel: String,
    @SerialName("scale_max") val scaleMax: Double,
    @SerialName("logo_uri") val logoUri: String? = null,
    @SerialName("comments_enabled") val commentsEnabled: Boolean = true
)

@Serializable
data class GroupUpdate(
    val name: String,
    @SerialName("cat1_label") val cat1Label: String,
    @SerialName("cat2_label") val cat2Label: String,
    @SerialName("bonus_label") val bonusLabel: String,
    @SerialName("scale_max") val scaleMax: Double,
    @SerialName("logo_uri") val logoUri: String?,
    @SerialName("comments_enabled") val commentsEnabled: Boolean
)

@Serializable
data class SubjectInsert(
    @SerialName("group_id") val groupId: String? = null,
    val name: String,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("cat1_label") val cat1Label: String,
    @SerialName("cat2_label") val cat2Label: String,
    @SerialName("bonus_label") val bonusLabel: String,
    @SerialName("created_by_device_id") val createdByDeviceId: String
)

@Serializable
data class RatingUpsert(
    @SerialName("subject_instance_id") val subjectInstanceId: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("author_nickname") val authorNickname: String,
    @SerialName("is_anonymous") val isAnonymous: Boolean,
    @SerialName("cat1_score") val cat1Score: Double,
    @SerialName("cat2_score") val cat2Score: Double,
    @SerialName("has_bonus") val hasBonus: Boolean,
    val note: String?,
    @SerialName("updated_at") val updatedAt: String
)

data class SubjectWithRating(
    val subject: SubjectInstance,
    val rating: Rating
)

@Serializable
data class GroupMember(
    val deviceId: String,
    val nickname: String,
    val isAdmin: Boolean = false
)
