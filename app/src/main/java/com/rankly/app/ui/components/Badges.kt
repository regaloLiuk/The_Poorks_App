package com.rankly.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors

/** Etichetta a pillola (stato, tipologia, ruolo). */
@Composable
fun TagPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PoorksColors.TextSecondary,
    container: Color = color.copy(alpha = 0.16f),
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        }
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Ruolo dell'utente nel gruppo: [ADMIN] in oro, [VALUTATORE] neutro. */
@Composable
fun RoleBadge(isAdmin: Boolean, modifier: Modifier = Modifier) {
    TagPill(
        text = if (isAdmin) "ADMIN" else "VALUTATORE",
        color = if (isAdmin) PoorksColors.Gold else PoorksColors.TextSecondary,
        modifier = modifier
    )
}

/** Tipologia del soggetto: 🎬 Fantasia (rosa) oppure 👤 Reale (azzurro). */
@Composable
fun TypeChip(type: SubjectType, modifier: Modifier = Modifier) {
    TagPill(
        text = if (type == SubjectType.REAL) "👤 REALE" else "🎬 FANTASIA",
        color = if (type == SubjectType.REAL) PoorksColors.Sky else PoorksColors.PinkLight,
        modifier = modifier
    )
}

/** Posizione in classifica: oro, argento e bronzo per il podio, neutro per le altre. */
@Composable
fun RankBadge(position: Int?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val (container, content) = when (position) {
        1 -> PoorksColors.Gold to PoorksColors.OnAccent
        2 -> PoorksColors.Silver to PoorksColors.OnAccent
        3 -> PoorksColors.Bronze to PoorksColors.OnAccent
        else -> PoorksColors.CardHigh to PoorksColors.TextSecondary
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (position == null) "–" else "#$position",
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black
        )
    }
}

/**
 * Riquadro del punteggio: Totale medio con stella se il bonus è assegnato dalla maggioranza.
 * [total] null indica un soggetto ancora senza voti.
 */
@Composable
fun ScoreBox(
    total: Double?,
    maxTotal: Double,
    modifier: Modifier = Modifier,
    starred: Boolean = false,
    accent: Color = PoorksColors.TextPrimary
) {
    Column(
        modifier = modifier
            .widthIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (starred) PoorksColors.SunContainer else PoorksColors.CardHigh)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when {
                total == null -> "–"
                starred -> "${ScoreFormat.score(total)} ★"
                else -> ScoreFormat.score(total)
            },
            color = if (starred) PoorksColors.Sun else accent,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
        Text(
            text = "su ${ScoreFormat.number(maxTotal)}",
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

/** Piccola statistica "etichetta + valore" (es. "Carisma 4,5"). */
@Composable
fun StatChip(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = PoorksColors.TextPrimary) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(PoorksColors.NavyRaised)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp)
        )
        Text(text = value, color = valueColor, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Barra di avanzamento animata (medie per categoria, frequenza dei bonus). */
@Composable
fun MeterBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    brush: Brush = PoorksBrushes.Primary,
    height: Dp = 8.dp
) {
    val animated by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), label = "meter")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(PoorksColors.CardHigh)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(brush)
        )
    }
}
