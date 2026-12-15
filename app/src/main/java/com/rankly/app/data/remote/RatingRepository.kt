package com.rankly.app.data.remote

import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.RatingUpsert
import com.rankly.app.domain.model.SubjectInsert
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectUpdate
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order

/**
 * Accesso PostgREST a `subject_instances` e `ratings`.
 * Ogni query è filtrata lato database (gruppo, soggetti o dispositivo): l'app non scarica
 * mai voti o soggetti di gruppi a cui non partecipa.
 */
class RatingRepository {
    private val client get() = SupabaseClientProvider.requireClient()

    /** Soggetti dei gruppi indicati, dal più vecchio al più recente. */
    suspend fun subjectsForGroups(groupIds: Collection<String>): List<SubjectInstance> {
        if (groupIds.isEmpty()) return emptyList()
        return client.from(SUBJECTS)
            .select {
                filter { isIn("group_id", groupIds.toList()) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList()
    }

    suspend fun subjectsByIds(ids: Collection<String>): List<SubjectInstance> =
        ids.distinct().chunked(MAX_IDS_PER_QUERY).flatMap { chunk ->
            client.from(SUBJECTS)
                .select { filter { isIn("id", chunk) } }
                .decodeList<SubjectInstance>()
        }

    /** Voti dei soggetti indicati (suddivisi in blocchi per non superare la lunghezza dell'URL). */
    suspend fun ratingsForSubjects(subjectIds: Collection<String>): List<Rating> =
        subjectIds.distinct().chunked(MAX_IDS_PER_QUERY).flatMap { chunk ->
            client.from(RATINGS)
                .select { filter { isIn("subject_instance_id", chunk) } }
                .decodeList<Rating>()
        }

    /** Tutti i voti espressi da questo account (statistiche personali, inclusi gli anonimi). */
    suspend fun ratingsByUser(userId: String): List<Rating> =
        client.from(RATINGS)
            .select {
                filter { eq("user_id", userId) }
                order("updated_at", Order.DESCENDING)
            }
            .decodeList()

    /** True se almeno un soggetto del gruppo ha ricevuto un voto (struttura di voto bloccata). */
    suspend fun groupHasRatings(groupId: String): Boolean {
        val subjectIds = subjectsForGroups(listOf(groupId)).mapNotNull { it.id }
        if (subjectIds.isEmpty()) return false
        return subjectIds.chunked(MAX_IDS_PER_QUERY).any { chunk ->
            client.from(RATINGS)
                .select {
                    filter { isIn("subject_instance_id", chunk) }
                    limit(1)
                }
                .decodeList<Rating>()
                .isNotEmpty()
        }
    }

    suspend fun createSubject(insert: SubjectInsert): SubjectInstance =
        client.from(SUBJECTS)
            .insert(insert) { select() }
            .decodeSingle()

    suspend fun updateSubject(subjectId: String, update: SubjectUpdate): SubjectInstance =
        client.from(SUBJECTS)
            .update(update) {
                select()
                filter { eq("id", subjectId) }
            }
            .decodeSingle()

    /** Elimina un soggetto: i voti collegati vengono rimossi dal vincolo ON DELETE CASCADE. */
    suspend fun deleteSubject(subjectId: String) {
        client.from(SUBJECTS).delete {
            filter { eq("id", subjectId) }
        }
    }

    /** Inserisce o aggiorna il voto dell'account (vincolo `subject_instance_id, user_id`). */
    suspend fun upsertRating(rating: RatingUpsert) {
        client.from(RATINGS).upsert(rating) {
            onConflict = "subject_instance_id,user_id"
        }
    }

    private companion object {
        const val SUBJECTS = "subject_instances"
        const val RATINGS = "ratings"
        const val MAX_IDS_PER_QUERY = 100
    }
}
