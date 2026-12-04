package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupLeaderboardEntry
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.RatingUpsert
import com.rankly.app.domain.model.SubjectInsert
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.domain.model.SubjectWithRating
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant

class RatingRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    suspend fun personalRatings(deviceId: String): List<SubjectWithRating> {
        val ratings = client.from("ratings").select(Columns.ALL) {
            filter { eq("device_id", deviceId) }
        }.decodeList<Rating>()
        if (ratings.isEmpty()) return emptyList()

        val subjects = client.from("subject_instances").select(Columns.ALL)
            .decodeList<SubjectInstance>()
            .associateBy { it.id }
        return ratings.mapNotNull { rating ->
            subjects[rating.subjectInstanceId]?.let { SubjectWithRating(it, rating) }
        }.sortedByDescending { it.rating.totalScore }
    }

    suspend fun groupLeaderboard(groupId: String): List<GroupLeaderboardEntry> =
        client.from("group_leaderboard_view").select(Columns.ALL) {
            filter { eq("group_id", groupId) }
        }.decodeList<GroupLeaderboardEntry>()
            .sortedByDescending { it.avgTotalScore ?: 0.0 }

    suspend fun subjectsForGroup(groupId: String): List<SubjectInstance> =
        client.from("subject_instances").select(Columns.ALL) {
            filter { eq("group_id", groupId) }
        }.decodeList()

    /**
     * Recupera i membri effettivi di un gruppo tramite l'amministratore e i dispositivi
     * che hanno espresso almeno un voto sui soggetti del gruppo.
     */
    suspend fun groupMembers(group: FriendGroup): List<GroupMember> {
        val subjects = subjectsForGroup(group.id ?: return listOf(
            GroupMember(group.createdByDeviceId, "Amministratore", true)
        ))
        val subjectIds = subjects.mapNotNull { it.id }.toSet()
        val ratings = if (subjectIds.isEmpty()) {
            emptyList()
        } else {
            client.from("ratings").select(Columns.ALL).decodeList<Rating>()
                .filter { it.subjectInstanceId in subjectIds }
        }
        val memberMap = linkedMapOf<String, GroupMember>()
        memberMap[group.createdByDeviceId] = GroupMember(
            deviceId = group.createdByDeviceId,
            nickname = "Amministratore",
            isAdmin = true
        )
        ratings.forEach { rating ->
            if (rating.isAnonymous) {
                memberMap.putIfAbsent(
                    rating.deviceId,
                    GroupMember(rating.deviceId, "Utente Anonimo")
                )
            } else {
                val nickname = rating.authorNickname?.takeIf { it.isNotBlank() } ?: "Valutatore"
                memberMap[rating.deviceId] = GroupMember(rating.deviceId, nickname)
            }
        }
        return memberMap.values.sortedWith(
            compareByDescending<GroupMember> { it.isAdmin }.thenBy { it.nickname }
        )
    }

    suspend fun ratingsForSubject(subjectId: String): List<Rating> =
        client.from("ratings").select(Columns.ALL) {
            filter { eq("subject_instance_id", subjectId) }
            order("updated_at", Order.DESCENDING)
        }.decodeList()

    suspend fun createSubject(
        name: String,
        type: SubjectType,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        group: FriendGroup?,
        deviceId: String
    ): SubjectInstance =
        client.from("subject_instances")
            .insert(
                SubjectInsert(
                    groupId = group?.id,
                    name = name,
                    subjectType = type,
                    cat1Label = cat1Label,
                    cat2Label = cat2Label,
                    bonusLabel = bonusLabel,
                    createdByDeviceId = deviceId
                )
            ) { select() }
            .decodeSingle()

    suspend fun upsertRating(
        subjectId: String,
        deviceId: String,
        nickname: String,
        anonymous: Boolean,
        cat1Score: Double,
        cat2Score: Double,
        hasBonus: Boolean,
        note: String
    ) {
        client.from("ratings").upsert(
            RatingUpsert(
                subjectInstanceId = subjectId,
                deviceId = deviceId,
                authorNickname = nickname,
                isAnonymous = anonymous,
                cat1Score = cat1Score.coerceIn(0.0, 5.0),
                cat2Score = cat2Score.coerceIn(0.0, 5.0),
                hasBonus = hasBonus,
                note = note.trim().take(280).ifBlank { null },
                updatedAt = Instant.now().toString()
            )
        ) {
            onConflict = "subject_instance_id,device_id"
        }
    }
}
