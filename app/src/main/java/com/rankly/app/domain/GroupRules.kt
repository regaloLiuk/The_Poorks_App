package com.rankly.app.domain

import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupDraft

/**
 * Regole di configurazione di un gruppo di voto (creazione e gestione da parte dell'Amministratore).
 */
object GroupRules {
    const val MIN_CATEGORIES = 1
    const val MAX_CATEGORIES = 5
    const val MAX_BONUSES = 3
    const val MIN_SCORE_MAX = 1.0
    const val MAX_SCORE_MAX = 100.0
    const val BONUS_STEP = 0.5
    const val MAX_GROUP_NAME_LENGTH = 80
    const val MAX_LABEL_LENGTH = 50
    const val MAX_SUBJECT_NAME_LENGTH = 120
    const val MAX_SUBTITLE_LENGTH = 80
    const val MAX_NICKNAME_LENGTH = 50
    const val MAX_NOTE_LENGTH = 280

    /** Passi consentiti per gli slider delle categorie. */
    val ALLOWED_STEPS = listOf(0.5, 1.0)

    const val LOCKED_STRUCTURE_MESSAGE =
        "Nel gruppo ci sono già dei voti: numero di categorie, scala e valori dei bonus sono bloccati. " +
            "Puoi ancora rinominare categorie e bonus."

    /** Valida la bozza del gruppo; restituisce il primo errore trovato oppure null. */
    fun validate(draft: GroupDraft): String? {
        val name = draft.name.trim()
        val categories = draft.categories.map { it.trim() }
        val bonusNames = draft.bonuses.map { it.name.trim() }
        return when {
            name.isEmpty() -> "Inserisci il nome del gruppo."
            name.length > MAX_GROUP_NAME_LENGTH -> "Il nome del gruppo può avere al massimo $MAX_GROUP_NAME_LENGTH caratteri."
            !draft.allowAnonymousRatings && draft.countAnonymousInResults ->
                "Se gli voti anonimi non sono accettati, non possono influenzare il risultato."
            categories.size !in MIN_CATEGORIES..MAX_CATEGORIES -> "Scegli da $MIN_CATEGORIES a $MAX_CATEGORIES categorie."
            categories.any { it.isEmpty() } -> "Dai un nome a tutte le categorie."
            categories.any { it.length > MAX_LABEL_LENGTH } -> "Il nome di una categoria può avere al massimo $MAX_LABEL_LENGTH caratteri."
            categories.hasDuplicatesIgnoringCase() -> "Le categorie devono avere nomi diversi."
            draft.scoreMax !in MIN_SCORE_MAX..MAX_SCORE_MAX || draft.scoreMax % 1.0 != 0.0 ->
                "La scala deve essere un numero intero tra ${MIN_SCORE_MAX.toInt()} e ${MAX_SCORE_MAX.toInt()}."
            draft.scoreStep !in ALLOWED_STEPS -> "Scegli un passo di 0,5 oppure 1."
            draft.bonuses.size > MAX_BONUSES -> "Puoi configurare al massimo $MAX_BONUSES bonus."
            bonusNames.any { it.isEmpty() } -> "Dai un nome a tutti i bonus."
            bonusNames.any { it.length > MAX_LABEL_LENGTH } -> "Il nome di un bonus può avere al massimo $MAX_LABEL_LENGTH caratteri."
            bonusNames.hasDuplicatesIgnoringCase() -> "I bonus devono avere nomi diversi."
            draft.bonuses.any { !isValidBonusValue(it.value, draft.scoreMax) } ->
                "Il valore di ogni bonus deve essere tra 0,5 e ${ScoreFormat.number(draft.scoreMax)} (a passi di 0,5)."
            else -> null
        }
    }

    /**
     * True se la bozza modifica la struttura di voto (numero di categorie, scala, passo,
     * numero o valore dei bonus). Dopo il primo voto queste modifiche sono vietate
     * per mantenere coerenti le medie già calcolate; i nomi restano sempre modificabili.
     */
    fun isStructureChanged(group: FriendGroup, draft: GroupDraft): Boolean =
        group.subjectType != draft.subjectType ||
            group.allowAnonymousRatings != draft.allowAnonymousRatings ||
            group.countAnonymousInResults != draft.countAnonymousInResults ||
            group.categories.size != draft.categories.size ||
            group.scoreMax != draft.scoreMax ||
            group.scoreStep != draft.scoreStep ||
            group.bonuses.size != draft.bonuses.size ||
            group.bonuses.zip(draft.bonuses).any { (current, edited) -> current.value != edited.value }

    private fun isValidBonusValue(value: Double, scoreMax: Double): Boolean {
        if (value < BONUS_STEP || value > scoreMax) return false
        val steps = value / BONUS_STEP
        return kotlin.math.abs(steps - Math.round(steps)) < 1e-9
    }

    private fun List<String>.hasDuplicatesIgnoringCase(): Boolean =
        map { it.lowercase() }.toSet().size != size
}
