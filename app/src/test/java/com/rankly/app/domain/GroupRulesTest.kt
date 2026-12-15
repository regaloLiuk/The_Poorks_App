package com.rankly.app.domain

import com.rankly.app.domain.model.BonusDefinition
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupDraft
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupRulesTest {

    private val group = FriendGroup(
        id = "g",
        inviteCode = "POORK-ABC234",
        name = "Cinefili",
        ownerUserId = "admin",
        subjectType = SubjectType.FICTIONAL,
        categories = listOf("Recitazione", "Carisma"),
        bonuses = listOf(BonusDefinition("Iconico", 1.0)),
        scoreMax = 10.0,
        scoreStep = 0.5
    )

    private fun draft(
        categories: List<String> = group.categories,
        bonuses: List<BonusDefinition> = group.bonuses,
        scoreMax: Double = group.scoreMax
    ) = GroupDraft(
        name = group.name,
        logo = null,
        subjectType = group.subjectType,
        allowAnonymousRatings = group.allowAnonymousRatings,
        countAnonymousInResults = group.countAnonymousInResults,
        categories = categories,
        scoreMax = scoreMax,
        scoreStep = group.scoreStep,
        bonuses = bonuses,
        commentsEnabled = true
    )

    @Test
    fun `renaming categories and bonuses does not change the voting structure`() {
        val renamed = draft(
            categories = listOf("Stile", "Simpatia"),
            bonuses = listOf(BonusDefinition("Lode", 1.0))
        )

        assertFalse(GroupRules.isStructureChanged(group, renamed))
        assertNull(GroupRules.validate(renamed))
    }

    @Test
    fun `changing category count, scale or bonus value changes the structure`() {
        assertTrue(GroupRules.isStructureChanged(group, draft(categories = listOf("Unica"))))
        assertTrue(GroupRules.isStructureChanged(group, draft(scoreMax = 5.0)))
        assertTrue(GroupRules.isStructureChanged(group, draft(bonuses = listOf(BonusDefinition("Iconico", 2.0)))))
        assertTrue(GroupRules.isStructureChanged(group, draft(bonuses = emptyList())))
    }

    @Test
    fun `validation rejects bonus values off the half step or above the scale`() {
        assertNotNull(GroupRules.validate(draft(bonuses = listOf(BonusDefinition("Iconico", 0.3)))))
        assertNotNull(GroupRules.validate(draft(bonuses = listOf(BonusDefinition("Iconico", 11.0)))))
        assertNotNull(GroupRules.validate(draft(categories = listOf("Stile", "stile"))))
        assertNull(GroupRules.validate(draft(bonuses = listOf(BonusDefinition("Iconico", 1.5)))))
    }

    @Test
    fun `admin keeps the admin badge after voting and anonymous ratings stay hidden`() {
        val members = MemberResolver.resolve(
            group,
            memberships = emptyList(),
            ratings = listOf(
                Rating(subjectInstanceId = "s", userId = "admin", authorNickname = "Marco", scores = listOf(8.0, 8.0)),
                Rating(subjectInstanceId = "s", userId = "anon", authorNickname = "Segreto", isAnonymous = true)
            )
        )

        val admin = members.first { it.userId == "admin" }
        assertTrue(admin.isAdmin)
        assertEquals("Marco", admin.displayName)
        assertEquals(MemberResolver.ANONYMOUS_NAME, members.first { it.userId == "anon" }.displayName)
    }

    @Test
    fun `membership profiles expose account nickname and avatar`() {
        val members = MemberResolver.resolve(
            group,
            memberships = listOf(
                GroupMembership(groupId = "g", userId = "giulia", nickname = "Giulia", avatarData = "data:image/jpeg;base64,AAA")
            ),
            ratings = emptyList()
        )

        val giulia = members.first { it.userId == "giulia" }
        assertEquals("Giulia", giulia.displayName)
        assertEquals("data:image/jpeg;base64,AAA", giulia.avatar)
        assertTrue(members.first().isAdmin)
    }
}
