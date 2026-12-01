package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupInsert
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

    suspend fun create(name: String, inviteCode: String, deviceId: String): FriendGroup =
        client.from("groups")
            .insert(GroupInsert(inviteCode = inviteCode, name = name, createdByDeviceId = deviceId)) {
                select()
            }
            .decodeSingle<FriendGroup>()
}
