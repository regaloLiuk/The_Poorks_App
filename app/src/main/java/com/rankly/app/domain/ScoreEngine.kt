package com.rankly.app.domain

import com.rankly.app.domain.model.RankedSubject
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectStats
import kotlin.math.roundToLong

/**
 * Motore di valutazione v2 (fonte di verità: `.github/skills/rating-engine/SKILL.md`).
 *
 * - **Voto**: media aritmetica dei punteggi delle categorie, ognuno su scala `0..scoreMax`.
 * - **Bonus**: valori fissi sommati DOPO la media; non partecipano mai alla media.
 * - **Totale**: Voto + somma dei bonus assegnati (massimo = `scoreMax` + somma di tutti i bonus).
 *
 * Esempio: scala 0–10, categorie 8 e 9, bonus "Iconico" +1 → Voto 8.5, Totale 9.5 / 11.
 */
object ScoreEngine {

    /**
     * Arrotonda [value] al passo [step] più vicino e lo limita a `0..max`.
     * Usa l'arrotondamento "half up": uno slider a 1.4999 diventa 1.5 e non 1.0.
     */
    fun snap(value: Double, step: Double, max: Double): Double {
        val upperBound = max.coerceAtLeast(0.0)
        val clamped = value.coerceIn(0.0, upperBound)
        if (step <= 0.0) return clamped
        return ((clamped / step).roundToLong() * step).coerceIn(0.0, upperBound)
    }

    /** Voto di una singola valutazione: media delle categorie presenti (0 se assenti). */
    fun baseScore(scores: List<Double>, config: ScoringConfig): Double {
        val values = scores
            .take(config.categories.size)
            .map { it.coerceIn(0.0, config.scoreMax) }
        return if (values.isEmpty()) 0.0 else values.sum() / values.size
    }

    /** Punti bonus: somma dei bonus assegnati, ignorando indici duplicati o non validi. */
    fun bonusPoints(awarded: Collection<Int>, config: ScoringConfig): Double =
        awarded.toSet()
            .filter { it in config.bonuses.indices }
            .sumOf { config.bonuses[it].value.coerceAtLeast(0.0) }

    fun totalScore(scores: List<Double>, awarded: Collection<Int>, config: ScoringConfig): Double =
        baseScore(scores, config) + bonusPoints(awarded, config)

    fun totalScore(rating: Rating, config: ScoringConfig): Double =
        totalScore(rating.scores, rating.awardedBonuses, config)

    /** Totale riportato su 0..1 rispetto al massimo del gruppo (utile per confrontare scale diverse). */
    fun normalized(total: Double, config: ScoringConfig): Double =
        if (config.maxTotal <= 0.0) 0.0 else (total / config.maxTotal).coerceIn(0.0, 1.0)

    /** Medie di gruppo di un soggetto: Totale medio, media per categoria e frequenza dei bonus. */
    fun subjectStats(ratings: List<Rating>, config: ScoringConfig): SubjectStats {
        if (ratings.isEmpty()) {
            return SubjectStats(
                votes = 0,
                averageBase = 0.0,
                averageBonus = 0.0,
                averageTotal = 0.0,
                categoryAverages = List(config.categories.size) { 0.0 },
                bonusRates = List(config.bonuses.size) { 0.0 }
            )
        }
        val count = ratings.size.toDouble()
        val averageBase = ratings.sumOf { baseScore(it.scores, config) } / count
        val averageBonus = ratings.sumOf { bonusPoints(it.awardedBonuses, config) } / count
        val categoryAverages = config.categories.indices.map { index ->
            val values = ratings.mapNotNull { rating ->
                rating.scores.getOrNull(index)?.coerceIn(0.0, config.scoreMax)
            }
            if (values.isEmpty()) 0.0 else values.average()
        }
        val bonusRates = config.bonuses.indices.map { index ->
            ratings.count { rating -> index in rating.awardedBonuses } / count
        }
        return SubjectStats(
            votes = ratings.size,
            averageBase = averageBase,
            averageBonus = averageBonus,
            averageTotal = averageBase + averageBonus,
            categoryAverages = categoryAverages,
            bonusRates = bonusRates
        )
    }

    /**
     * Classifica di gruppo: soggetti votati ordinati per Totale medio decrescente
     * (a parità: più voti, poi nome), seguiti dai soggetti senza voti e senza posizione.
     */
    fun rank(
        subjects: List<SubjectInstance>,
        ratingsBySubject: Map<String, List<Rating>>,
        config: ScoringConfig
    ): List<RankedSubject> {
        val withStats = subjects.map { subject ->
            val ratings = subject.id?.let { ratingsBySubject[it] }.orEmpty()
            subject to subjectStats(ratings, config)
        }
        val voted = withStats
            .filter { (_, stats) -> stats.hasVotes }
            .sortedWith(
                compareByDescending<Pair<SubjectInstance, SubjectStats>> { it.second.averageTotal }
                    .thenByDescending { it.second.votes }
                    .thenBy { it.first.name.lowercase() }
            )
        val unvoted = withStats
            .filter { (_, stats) -> !stats.hasVotes }
            .sortedBy { it.first.name.lowercase() }
        return voted.mapIndexed { index, (subject, stats) -> RankedSubject(subject, stats, index + 1) } +
            unvoted.map { (subject, stats) -> RankedSubject(subject, stats, null) }
    }

    /** Valida un voto rispetto alla configurazione del gruppo; restituisce il messaggio d'errore o null. */
    fun validateRating(scores: List<Double>, awarded: Collection<Int>, config: ScoringConfig): String? = when {
        config.categories.isEmpty() -> "Il gruppo non ha categorie di voto."
        scores.size != config.categories.size -> "Assegna un punteggio a tutte le categorie."
        scores.any { it < 0.0 || it > config.scoreMax } ->
            "I punteggi devono essere compresi tra 0 e ${ScoreFormat.number(config.scoreMax)}."
        awarded.any { it !in config.bonuses.indices } -> "Bonus non valido per questo gruppo."
        else -> null
    }
}
