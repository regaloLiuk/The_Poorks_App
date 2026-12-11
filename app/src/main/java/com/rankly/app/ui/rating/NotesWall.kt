package com.rankly.app.ui.rating

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.MemberResolver
import com.rankly.app.domain.RelativeTime
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.ScoreBox
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.theme.PoorksColors

/**
 * Nota del Social Notes Wall. Regole di anonimato (skill `rating-engine`): se il voto è anonimo
 * l'autore è "Utente Anonimo" con avatar generico; il proprio voto è sempre riconoscibile
 * dall'etichetta "IL TUO VOTO" (visibile solo su questo dispositivo).
 */
@Composable
fun NoteCard(
    rating: Rating,
    config: ScoringConfig,
    isOwn: Boolean,
    author: GroupMember?,
    modifier: Modifier = Modifier
) {
    val authorName = MemberResolver.noteAuthor(rating)
    val total = ScoreEngine.totalScore(rating, config)
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        color = PoorksColors.NavyRaised,
        borderColor = if (isOwn) PoorksColors.Pink.copy(alpha = 0.55f) else PoorksColors.OutlineSoft,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PoorksAvatar(
                image = if (rating.isAnonymous) null else author?.avatar,
                name = authorName,
                size = 40.dp,
                anonymous = rating.isAnonymous
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = authorName,
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RelativeTime.format(rating.updatedAt)?.let { time ->
                    Text(text = time, color = PoorksColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
            ScoreBox(
                total = total,
                maxTotal = config.maxTotal,
                starred = ScoreEngine.bonusPoints(rating.awardedBonuses, config) > 0.0
            )
        }
        Text(
            text = "“${rating.note.orEmpty()}”",
            color = PoorksColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium
        )
        if (isOwn) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TagPill(text = "IL TUO VOTO", color = PoorksColors.Pink)
                if (rating.isAnonymous) TagPill(text = "VOTO ANONIMO", color = PoorksColors.TextSecondary)
            }
        }
    }
}
