package com.rankly.app.ui.pending

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.RelativeTime
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.ui.GroupBoard
import com.rankly.app.ui.PreviewData
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.ChipFlow
import com.rankly.app.ui.components.EmptyState
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.MembersStrip
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.TypeChip
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

/**
 * "Da Valutare": soggetti del gruppo selezionato non ancora votati da questo dispositivo.
 */
@Composable
fun PendingScreen(
    board: GroupBoard,
    deviceId: String,
    myNickname: String,
    myAvatar: String,
    contentPadding: PaddingValues,
    onRate: (String) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = board.group.scoring
    val count = board.pending.size
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Da votare", color = PoorksColors.TextPrimary, style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = when (count) {
                        0 -> "Sei in pari con il gruppo"
                        1 -> "1 soggetto da votare"
                        else -> "$count soggetti da votare"
                    },
                    color = PoorksColors.Pink,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(text = board.group.name, color = PoorksColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        item(key = "stories") {
            MembersStrip(
                members = board.members,
                myDeviceId = deviceId,
                myName = myNickname,
                myAvatar = myAvatar,
                onMyProfileClick = onOpenProfile
            )
        }
        if (board.pending.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    emoji = "🎉",
                    title = "Hai votato tutti i soggetti!",
                    message = "Attendi le prossime proposte dell'Amministratore.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        items(board.pending, key = { it.id ?: it.name }) { subject ->
            PendingCard(
                subject = subject,
                config = config,
                adminName = board.adminName,
                onRate = { subject.id?.let(onRate) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun PendingCard(
    subject: SubjectInstance,
    config: ScoringConfig,
    adminName: String,
    onRate: () -> Unit,
    modifier: Modifier = Modifier
) {
    BentoCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeChip(type = subject.subjectType)
            Spacer(Modifier.weight(1f))
            RelativeTime.format(subject.createdAt)?.let { time ->
                TagPill(text = "Proposto $time", color = PoorksColors.TextMuted)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = subject.name, color = PoorksColors.TextPrimary, style = MaterialTheme.typography.headlineSmall)
            if (!subject.subtitle.isNullOrBlank()) {
                Text(text = subject.subtitle, color = PoorksColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = "Proposto da $adminName (Admin)",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        ChipFlow {
            config.categories.forEach { category ->
                TagPill(text = category, color = PoorksColors.PinkLight)
            }
            config.bonuses.forEach { bonus ->
                TagPill(text = "✨ ${bonus.name} ${ScoreFormat.signed(bonus.value)}", color = PoorksColors.Sun)
            }
        }
        GradientButton(text = "VOTA ORA ⭐", onClick = onRate, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949, heightDp = 900)
@Composable
private fun PendingPreview() {
    PoorksTheme {
        PendingScreen(
            board = PreviewData.board,
            deviceId = PreviewData.ME,
            myNickname = "Luca",
            myAvatar = "",
            contentPadding = PaddingValues(0.dp),
            onRate = {},
            onOpenProfile = {}
        )
    }
}
