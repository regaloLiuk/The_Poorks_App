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
 * Bonus configurato dall'Amministratore del gruppo (es. "Iconico" +1).
 *
 * Il valore viene sommato DOPO la somma delle categorie.
 * [value] non ha un valore di default così da essere sempre serializzato nel JSON del gruppo.
 */
@Serializable
data class BonusDefinition(
    val name: String,
    val value: Double
)

/**
 * Configurazione del motore di voto di un gruppo (vedi skill `rating-engine`).
 *
 * @property categories nomi delle categorie votate (1..5), ognuna su scala 0..[scoreMax].
 * @property bonuses bonus assegnabili (0..3), sommati dopo la somma delle categorie.
 * @property scoreMax valore massimo di ogni categoria.
 * @property scoreStep passo degli slider (0.5 oppure 1).
 */
data class ScoringConfig(
    val categories: List<String>,
    val bonuses: List<BonusDefinition>,
    val scoreMax: Double,
    val scoreStep: Double
) {
    /** Somma di tutti i bonus: è il massimo che si può aggiungere al voto base. */
    val maxBonusPoints: Double
        get() = bonuses.sumOf { it.value.coerceAtLeast(0.0) }

    /** Totale massimo raggiungibile: somma delle categorie al massimo + tutti i bonus. */
    val maxTotal: Double
        get() = scoreMax * categories.size + maxBonusPoints
}

/**
 * Gruppo condiviso tra amici accessibile tramite [inviteCode].
 * L'Amministratore è l'account [ownerUserId]; categorie, scala e bonus
 * sono definiti a livello di gruppo e valgono per tutti i soggetti del gruppo.
 */
@Serializable
data class FriendGroup(
    val id: String? = null,
    @SerialName("invite_code") val inviteCode: String,
    val name: String,
    @SerialName("owner_user_id") val ownerUserId: String,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("allow_anonymous_ratings") val allowAnonymousRatings: Boolean = true,
    @SerialName("count_anonymous_in_results") val countAnonymousInResults: Boolean = true,
    val categories: List<String> = DEFAULT_CATEGORIES,
    val bonuses: List<BonusDefinition> = DEFAULT_BONUSES,
    @SerialName("score_max") val scoreMax: Double = DEFAULT_SCORE_MAX,
    @SerialName("score_step") val scoreStep: Double = DEFAULT_SCORE_STEP,
    @SerialName("logo_uri") val logoUri: String? = null,
    @SerialName("comments_enabled") val commentsEnabled: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null
) {
    val scoring: ScoringConfig
        get() = ScoringConfig(categories, bonuses, scoreMax, scoreStep)

    /** Il ruolo è relativo al gruppo: è Amministratore solo l'account proprietario. */
    fun isAdmin(userId: String): Boolean = userId.isNotBlank() && ownerUserId == userId

    companion object {
        val DEFAULT_CATEGORIES = listOf("Categoria 1", "Categoria 2")
        val DEFAULT_BONUSES = listOf(BonusDefinition(name = "Bonus", value = 1.0))
        const val DEFAULT_SCORE_MAX = 10.0
        const val DEFAULT_SCORE_STEP = 0.5
    }
}

/**
 * Soggetto proposto da qualsiasi membro del gruppo.
 * Le etichette di voto non sono copiate sul soggetto: derivano sempre dal gruppo.
 */
@Serializable
data class SubjectInstance(
    val id: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    val name: String,
    val subtitle: String? = null,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("avatar_data") val avatarData: String? = null,
    @SerialName("source_url") val sourceUrl: String? = null,
    @SerialName("created_by_user_id") val createdByUserId: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

/**
 * Singola valutazione espressa da un account su un [SubjectInstance].
 *
 * [scores] è allineato per indice alle categorie del gruppo; [awardedBonuses] contiene
 * gli indici dei bonus assegnati. Il totale si calcola con `ScoreEngine.totalScore`.
 * Se [isAnonymous] è true, [authorNickname] è sempre null: resta solo [userId]
 * per consentire all'autore di aggiornare il proprio voto.
 */
@Serializable
data class Rating(
    val id: String? = null,
    @SerialName("subject_instance_id") val subjectInstanceId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("author_nickname") val authorNickname: String? = null,
    @SerialName("is_anonymous") val isAnonymous: Boolean = false,
    val scores: List<Double> = emptyList(),
    @SerialName("awarded_bonuses") val awardedBonuses: List<Int> = emptyList(),
    val note: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

/**
 * Riga della tabella `group_members`: collega un account a un gruppo.
 */
@Serializable
data class GroupMembership(
    @SerialName("group_id") val groupId: String,
    @SerialName("user_id") val userId: String,
    val nickname: String? = null,
    @SerialName("avatar_data") val avatarData: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null
)

/**
 * Modalità della Pagina Voto:
 * - [Create]: ogni membro propone un nuovo soggetto e assegna il primo voto.
 * - [Contribute]: voto su un soggetto esistente; nome, tipologia ed etichette sono in sola lettura.
 */
sealed interface RatingFormMode {
    data object Create : RatingFormMode
    data class Contribute(val existingSubject: SubjectInstance) : RatingFormMode
}

/**
 * Dati inseriti nella Pagina Voto, validati da `ScoreEngine.validateRating`.
 */
data class RatingInput(
    val scores: List<Double>,
    val awardedBonuses: Set<Int>,
    val anonymous: Boolean,
    val note: String
)

/**
 * Bozza di configurazione del gruppo compilata in creazione o nella gestione gruppo.
 * [logo] è una miniatura in formato data URI (o null).
 */
data class GroupDraft(
    val name: String,
    val logo: String?,
    val subjectType: SubjectType,
    val allowAnonymousRatings: Boolean,
    val countAnonymousInResults: Boolean,
    val categories: List<String>,
    val scoreMax: Double,
    val scoreStep: Double,
    val bonuses: List<BonusDefinition>,
    val commentsEnabled: Boolean
)

/**
 * Statistiche aggregate di un soggetto (medie aritmetiche sui voti del gruppo).
 *
 * @property averageBase media dei voti base (somma delle categorie di ciascun voto).
 * @property averageBonus media dei punti bonus per voto.
 * @property averageTotal media dei totali = [averageBase] + [averageBonus].
 * @property categoryAverages media di ogni categoria, allineata alle categorie del gruppo.
 * @property bonusRates quota (0..1) di voti che hanno assegnato ciascun bonus.
 */
data class SubjectStats(
    val votes: Int,
    val averageBase: Double,
    val averageBonus: Double,
    val averageTotal: Double,
    val categoryAverages: List<Double>,
    val bonusRates: List<Double>
) {
    val hasVotes: Boolean
        get() = votes > 0
}

/**
 * Soggetto con le sue statistiche e la posizione in classifica ([position] è null finché
 * il soggetto non riceve il primo voto).
 */
data class RankedSubject(
    val subject: SubjectInstance,
    val stats: SubjectStats,
    val position: Int?
)

/**
 * Partecipante mostrato nella barra membri e nella schermata Gruppo.
 * Per i membri anonimi [displayName] è "Utente Anonimo" e [avatar] è sempre null.
 */
data class GroupMember(
    val userId: String,
    val displayName: String,
    val avatar: String? = null,
    val isAdmin: Boolean = false
)

/**
 * Payload di aggiornamento del gruppo. Nessun campo ha valori di default: con la
 * serializzazione di supabase-kt i default verrebbero omessi dal JSON.
 */
@Serializable
data class GroupUpdate(
    val name: String,
    val categories: List<String>,
    val bonuses: List<BonusDefinition>,
    @SerialName("score_max") val scoreMax: Double,
    @SerialName("score_step") val scoreStep: Double,
    @SerialName("logo_uri") val logoUri: String?,
    @SerialName("comments_enabled") val commentsEnabled: Boolean
)

@Serializable
data class SubjectInsert(
    @SerialName("group_id") val groupId: String,
    val name: String,
    val subtitle: String?,
    @SerialName("subject_type") val subjectType: SubjectType,
    @SerialName("avatar_data") val avatarData: String?,
    @SerialName("source_url") val sourceUrl: String?,
    @SerialName("created_by_user_id") val createdByUserId: String
)

@Serializable
data class SubjectUpdate(
    val name: String,
    val subtitle: String?,
    @SerialName("avatar_data") val avatarData: String?,
    @SerialName("source_url") val sourceUrl: String?
)

/**
 * Payload dell'upsert sul vincolo `(subject_instance_id, user_id)`.
 * Tutti i campi sono sempre serializzati: PostgREST aggiorna solo le colonne presenti,
 * quindi un campo omesso (es. una nota cancellata) non verrebbe azzerato.
 */
@Serializable
data class RatingUpsert(
    @SerialName("subject_instance_id") val subjectInstanceId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("author_nickname") val authorNickname: String?,
    @SerialName("is_anonymous") val isAnonymous: Boolean,
    val scores: List<Double>,
    @SerialName("awarded_bonuses") val awardedBonuses: List<Int>,
    val note: String?,
    @SerialName("updated_at") val updatedAt: String
)

/**
 * Le appartenenze sono create dalle RPC del database e non vengono aggiornate dal client.
 */
