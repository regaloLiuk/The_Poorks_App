package com.rankly.app.ui

import com.rankly.app.domain.MemberResolver
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.model.BonusDefinition
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType

/**
 * Dati mock realistici per le `@Preview` Compose (nessuna chiamata di rete).
 */
internal object PreviewData {
    const val ME = "device-luca"
    const val ADMIN = "device-marco"

    val group = FriendGroup(
        id = "group-1",
        inviteCode = "POORK-7KQ2MX",
        name = "Cinefili & Serie TV",
        ownerUserId = ADMIN,
        subjectType = SubjectType.FICTIONAL,
        categories = listOf("Recitazione", "Carisma"),
        bonuses = listOf(BonusDefinition(name = "Iconico", value = 1.0)),
        scoreMax = 10.0,
        scoreStep = 0.5
    )

    private val subjects = listOf(
        SubjectInstance(
            id = "s-walter",
            groupId = "group-1",
            name = "Walter White",
            subtitle = "Breaking Bad",
            subjectType = SubjectType.FICTIONAL,
            createdByUserId = ADMIN,
            createdAt = "2026-12-01T10:00:00+00:00"
        ),
        SubjectInstance(
            id = "s-keanu",
            groupId = "group-1",
            name = "Keanu Reeves",
            subjectType = SubjectType.REAL,
            createdByUserId = ADMIN,
            createdAt = "2026-12-02T10:00:00+00:00"
        ),
        SubjectInstance(
            id = "s-piton",
            groupId = "group-1",
            name = "Severus Piton",
            subtitle = "Harry Potter",
            subjectType = SubjectType.FICTIONAL,
            createdByUserId = ADMIN,
            createdAt = "2026-12-03T10:00:00+00:00"
        ),
        SubjectInstance(
            id = "s-pedro",
            groupId = "group-1",
            name = "Pedro Pascal",
            subtitle = "The Last of Us",
            subjectType = SubjectType.REAL,
            createdByUserId = ADMIN,
            createdAt = "2026-12-10T10:00:00+00:00"
        )
    )

    private val ratings = listOf(
        Rating(
            id = "r1",
            subjectInstanceId = "s-walter",
            userId = ADMIN,
            authorNickname = "Marco",
            scores = listOf(10.0, 10.0),
            awardedBonuses = listOf(0),
            note = "Semplicemente il miglior arco narrativo mai scritto per una serie TV.",
            updatedAt = "2026-12-11T12:00:00+00:00"
        ),
        Rating(
            id = "r2",
            subjectInstanceId = "s-walter",
            userId = ME,
            isAnonymous = true,
            scores = listOf(9.0, 9.5),
            awardedBonuses = listOf(0),
            note = "Ottimo personaggio, ma alla lunga diventa insopportabile.",
            updatedAt = "2026-12-10T18:00:00+00:00"
        ),
        Rating(
            id = "r3",
            subjectInstanceId = "s-keanu",
            userId = ADMIN,
            authorNickname = "Marco",
            scores = listOf(9.0, 10.0),
            updatedAt = "2026-12-09T18:00:00+00:00"
        ),
        Rating(
            id = "r4",
            subjectInstanceId = "s-piton",
            userId = ADMIN,
            authorNickname = "Marco",
            scores = listOf(8.0, 8.0),
            awardedBonuses = listOf(0),
            note = "Il plot twist più bello della saga.",
            updatedAt = "2026-12-08T18:00:00+00:00"
        )
    )

    private val memberships = listOf(
        GroupMembership(groupId = "group-1", userId = ADMIN, nickname = "Marco"),
        GroupMembership(groupId = "group-1", userId = ME, nickname = "Luca"),
        GroupMembership(groupId = "group-1", userId = "device-giulia", nickname = "Giulia"),
        GroupMembership(groupId = "group-1", userId = "device-anon", nickname = "Anonimo")
    )

    val board: GroupBoard by lazy {
        val bySubject = ratings.groupBy { it.subjectInstanceId }
        GroupBoard(
            group = group,
            entries = ScoreEngine.rank(subjects, bySubject, group.scoring),
            ratingsBySubject = bySubject,
            members = MemberResolver.resolve(group, memberships, ratings),
            pending = subjects.filter { subject -> ratings.none { it.subjectInstanceId == subject.id && it.userId == ME } },
            myMembership = memberships.first { it.userId == ME },
            totalVotes = ratings.size
        )
    }

    val uiState: RanklyUiState by lazy {
        RanklyUiState(
            authStatus = AuthStatus.SIGNED_IN,
            isInitialLoading = false,
            hasLoadedOnce = true,
            deviceId = ME,
            nickname = "luca.rossi",
            savedGroupCodes = listOf(group.inviteCode),
            selectedGroupCode = group.inviteCode,
            groups = listOf(group),
            boards = mapOf(group.id.orEmpty() to board),
            personalVotes = ratings.filter { it.userId == ME }.mapNotNull { rating ->
                val subject = subjects.firstOrNull { it.id == rating.subjectInstanceId } ?: return@mapNotNull null
                PersonalVote(
                    subject = subject,
                    groupName = group.name,
                    rating = rating,
                    total = ScoreEngine.totalScore(rating, group.scoring),
                    maxTotal = group.scoring.maxTotal,
                    isInJoinedGroup = true
                )
            }
        )
    }
}
