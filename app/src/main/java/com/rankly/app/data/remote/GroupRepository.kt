package com.rankly.app.data.remote

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.GroupUpdate
import com.rankly.app.domain.model.SubjectType
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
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
    suspend fun joinByInviteCode(code: String): FriendGroup =
        client.postgrest.rpc(
            function = "join_group_by_invite_code",
            parameters = buildJsonObject {
                put("p_invite_code", code.trim().uppercase())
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
    suspend fun groupsForMember(userId: String): List<FriendGroup> {
        val groupIds = client.from(MEMBERS)
            .select(columns = Columns.list("group_id", "user_id")) {
                filter { eq("user_id", userId) }
            }
            .decodeList<GroupMembership>()
            .map { it.groupId }
            .distinct()
        return findByIds(groupIds)
    }

    suspend fun create(
        name: String,
        subjectType: SubjectType,
        allowAnonymousRatings: Boolean,
        countAnonymousInResults: Boolean,
        categories: List<String>,
        bonuses: List<com.rankly.app.domain.model.BonusDefinition>,
        scoreMax: Double,
        scoreStep: Double,
        logoUri: String?,
        commentsEnabled: Boolean
    ): FriendGroup = client.postgrest.rpc(
        function = "create_group",
        parameters = buildJsonObject {
            put("p_name", name)
            put("p_subject_type", subjectType.name)
            put("p_allow_anonymous_ratings", allowAnonymousRatings)
            put("p_count_anonymous_in_results", countAnonymousInResults)
            put("p_categories", JsonArray(categories.map(::JsonPrimitive)))
            put("p_bonuses", Json.encodeToJsonElement(bonuses))
            put("p_score_max", scoreMax)
            put("p_score_step", scoreStep)
            put("p_logo_uri", logoUri)
            put("p_comments_enabled", commentsEnabled)
        }
    ).decodeAs()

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
        return client.from(MEMBER_PROFILES)
            .select { filter { isIn("group_id", groupIds.toList()) } }
            .decodeList()
    }

    suspend fun removeMember(groupId: String, userId: String) {
        client.from(MEMBERS).delete {
            filter {
                eq("group_id", groupId)
                eq("user_id", userId)
            }
        }
    }

    private companion object {
        const val GROUPS = "groups"
        const val MEMBERS = "group_members"
        const val MEMBER_PROFILES = "group_member_profiles"
    }
}
