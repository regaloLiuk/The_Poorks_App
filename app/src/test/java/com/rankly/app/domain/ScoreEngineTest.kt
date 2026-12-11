package com.rankly.app.domain

import com.rankly.app.domain.model.BonusDefinition
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreEngineTest {

    private val config = ScoringConfig(
        categories = listOf("Recitazione", "Carisma"),
        bonuses = listOf(BonusDefinition("Iconico", 1.0), BonusDefinition("Plot Twist", 0.5)),
        scoreMax = 10.0,
        scoreStep = 0.5
    )

    private fun rating(subjectId: String, vararg scores: Double, bonuses: List<Int> = emptyList()) =
        Rating(subjectInstanceId = subjectId, deviceId = "device-$subjectId-${scores.sum()}", scores = scores.toList(), awardedBonuses = bonuses)

    @Test
    fun `total is the category average plus bonuses outside the average`() {
        val total = ScoreEngine.totalScore(listOf(8.0, 9.0), setOf(0), config)

        assertEquals(9.5, total, 1e-9)
        assertEquals(11.5, config.maxTotal, 1e-9)
    }

    @Test
    fun `snap rounds half up to the step instead of truncating`() {
        assertEquals(1.5, ScoreEngine.snap(1.4999999, step = 0.5, max = 10.0), 1e-9)
        assertEquals(7.5, ScoreEngine.snap(7.26, step = 0.5, max = 10.0), 1e-9)
        assertEquals(7.0, ScoreEngine.snap(7.2, step = 1.0, max = 10.0), 1e-9)
        assertEquals(10.0, ScoreEngine.snap(12.0, step = 0.5, max = 10.0), 1e-9)
        assertEquals(0.0, ScoreEngine.snap(-3.0, step = 0.5, max = 10.0), 1e-9)
    }

    @Test
    fun `bonus points ignore duplicated and unknown indices`() {
        assertEquals(1.5, ScoreEngine.bonusPoints(listOf(0, 0, 1, 7, -1), config), 1e-9)
    }

    @Test
    fun `subject stats average totals, categories and bonus frequency`() {
        val stats = ScoreEngine.subjectStats(
            listOf(
                rating("a", 10.0, 10.0, bonuses = listOf(0)),
                rating("a", 6.0, 8.0)
            ),
            config
        )

        assertEquals(2, stats.votes)
        assertEquals(8.5, stats.averageBase, 1e-9)
        assertEquals(0.5, stats.averageBonus, 1e-9)
        assertEquals(9.0, stats.averageTotal, 1e-9)
        assertEquals(listOf(8.0, 9.0), stats.categoryAverages)
        assertEquals(listOf(0.5, 0.0), stats.bonusRates)
    }

    @Test
    fun `ranking orders by average total and keeps unvoted subjects last without position`() {
        val subjects = listOf("low", "none", "high").map { id ->
            SubjectInstance(id = id, groupId = "g", name = id, subjectType = SubjectType.REAL)
        }
        val ranked = ScoreEngine.rank(
            subjects,
            mapOf(
                "low" to listOf(rating("low", 5.0, 5.0)),
                "high" to listOf(rating("high", 9.0, 9.0, bonuses = listOf(0)))
            ),
            config
        )

        assertEquals(listOf("high", "low", "none"), ranked.map { it.subject.id })
        assertEquals(1, ranked[0].position)
        assertEquals(2, ranked[1].position)
        assertNull(ranked[2].position)
    }

    @Test
    fun `rating validation requires one score per category within the scale`() {
        assertEquals("Assegna un punteggio a tutte le categorie.", ScoreEngine.validateRating(listOf(5.0), emptySet(), config))
        assertNull(ScoreEngine.validateRating(listOf(5.0, 10.0), setOf(1), config))
        assertEquals("Bonus non valido per questo gruppo.", ScoreEngine.validateRating(listOf(5.0, 5.0), setOf(3), config))
    }
}
