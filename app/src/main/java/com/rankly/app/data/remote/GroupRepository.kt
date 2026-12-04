package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupInsert
import com.rankly.app.domain.model.GroupUpdate
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns

class GroupRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    suspend fun findByInviteCode(code: String): FriendGroup? =
        client.from("groups")
            .select(Columns.ALL) {
                filter { eq("invite_code", code.uppercase().trim()) }
            }
            .decodeList<FriendGroup>()
            .firstOrNull()

    suspend fun create(
        name: String,
        inviteCode: String,
        deviceId: String,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        scaleMax: Double,
        logoUri: String?,
        commentsEnabled: Boolean
    ): FriendGroup =
        client.from("groups")
            .insert(
                GroupInsert(
                    inviteCode = inviteCode,
                    name = name,
                    createdByDeviceId = deviceId,
                    cat1Label = cat1Label,
                    cat2Label = cat2Label,
                    bonusLabel = bonusLabel,
                    scaleMax = scaleMax,
                    logoUri = logoUri,
                    commentsEnabled = commentsEnabled
                )
            ) {
                select()
            }
            .decodeSingle<FriendGroup>()

    suspend fun update(
        groupId: String,
        name: String,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        scaleMax: Double,
        logoUri: String?,
        commentsEnabled: Boolean
    ): FriendGroup =
        client.from("groups")
            .update(
                GroupUpdate(
                    name = name,
                    cat1Label = cat1Label,
                    cat2Label = cat2Label,
                    bonusLabel = bonusLabel,
                    scaleMax = scaleMax,
                    logoUri = logoUri,
                    commentsEnabled = commentsEnabled
                )
            ) {
                filter { eq("id", groupId) }
                select()
            }
            .decodeSingle<FriendGroup>()
}
