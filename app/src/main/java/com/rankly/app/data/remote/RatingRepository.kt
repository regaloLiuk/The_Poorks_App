package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupLeaderboardEntry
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
