package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupInsert
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.GroupUpdate
import com.rankly.app.domain.model.MembershipUpsert
import io.github.jan.supabase.postgrest.from

/**
 * Accesso PostgREST alle tabelle `groups` e `group_members`.
 */
class GroupRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    /** Cerca un gruppo per codice invito (normalizzato in maiuscolo). */
    suspend fun findByInviteCode(code: String): FriendGroup? =
        client.from(GROUPS)
            .select {
                filter { eq("invite_code", code.trim().uppercase()) }
                limit(1)
            }
            .decodeList<FriendGroup>()
            .firstOrNull()

    /** Gruppi per id: servono per mostrare i voti personali dati in gruppi già lasciati. */
    suspend fun findByIds(ids: Collection<String>): List<FriendGroup> {
        if (ids.isEmpty()) return emptyList()
        return client.from(GROUPS)
            .select { filter { isIn("id", ids.toList()) } }
            .decodeList()
    }

    suspend fun create(insert: GroupInsert): FriendGroup =
        client.from(GROUPS)
            .insert(insert) { select() }
            .decodeSingle()

    /** Aggiorna le impostazioni: chiamato solo dopo il controllo del ruolo Amministratore nel ViewModel. */
    suspend fun update(groupId: String, update: GroupUpdate): FriendGroup =
        client.from(GROUPS)
            .update(update) {
                select()
                filter { eq("id", groupId) }
            }
            .decodeSingle()

    /** Membri di più gruppi in una sola richiesta (`group_id IN (...)`). */
    suspend fun membersOf(groupIds: Collection<String>): List<GroupMembership> {
        if (groupIds.isEmpty()) return emptyList()
        return client.from(MEMBERS)
            .select { filter { isIn("group_id", groupIds.toList()) } }
            .decodeList()
    }

    /** Registra o aggiorna la partecipazione del dispositivo (upsert su `group_id, device_id`). */
    suspend fun upsertMember(member: MembershipUpsert) {
        client.from(MEMBERS).upsert(member) {
            onConflict = "group_id,device_id"
        }
    }

    suspend fun removeMember(groupId: String, deviceId: String) {
        client.from(MEMBERS).delete {
            filter {
                eq("group_id", groupId)
                eq("device_id", deviceId)
            }
        }
    }

    private companion object {
        const val GROUPS = "groups"
        const val MEMBERS = "group_members"
    }
}
