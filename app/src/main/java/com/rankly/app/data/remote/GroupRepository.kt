package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupInsert
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.GroupUpdate
import com.rankly.app.domain.model.MembershipUpsert
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Accesso PostgREST alle tabelle `groups` e `group_members`.
 */
class GroupRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    /**
     * Entra in un gruppo tramite una RPC SECURITY DEFINER: il codice invito può essere verificato
     * prima che l'utente diventi membro, senza esporre l'intera tabella groups in lettura pubblica.
     */
    suspend fun joinByInviteCode(
        code: String,
        nickname: String?,
        avatarData: String?,
        anonymous: Boolean,
        deviceId: String
    ): FriendGroup =
        client.postgrest.rpc(
            function = "join_group_by_invite_code",
            parameters = buildJsonObject {
                put("p_invite_code", code.trim().uppercase())
                put("p_nickname", nickname)
                put("p_avatar_data", avatarData)
                put("p_anonymous", anonymous)
                put("p_device_id", deviceId)
            }
        ).decodeAs()

    /** Gruppi per id: partecipazioni dell'account e voti personali dati in gruppi già lasciati. */
    suspend fun findByIds(ids: Collection<String>): List<FriendGroup> {
        if (ids.isEmpty()) return emptyList()
        return client.from(GROUPS)
            .select { filter { isIn("id", ids.toList()) } }
            .decodeList()
    }

    /**
     * Gruppi in cui l'account è registrato come membro, compresi quelli aggiunti da altri
     * dispositivi (app o PWA): così l'elenco è lo stesso ovunque si acceda. Della tabella membri
     * si leggono solo le colonne necessarie, senza scaricare gli avatar.
     */
    suspend fun groupsForMember(deviceId: String): List<FriendGroup> {
        val groupIds = client.from(MEMBERS)
            .select(columns = Columns.list("group_id", "device_id")) {
                filter { eq("device_id", deviceId) }
            }
            .decodeList<GroupMembership>()
            .map { it.groupId }
            .distinct()
        return findByIds(groupIds)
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

    /** Registra o aggiorna la partecipazione dell'account (upsert su `group_id, device_id`). */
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
