package com.rankly.app.ui.rating

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.RankedSubject
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectStats
import com.rankly.app.ui.GroupBoard
import com.rankly.app.ui.PreviewData
import com.rankly.app.ui.components.BannerTone
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.BottomActionBar
import com.rankly.app.ui.components.ChipFlow
import com.rankly.app.ui.components.CircleIconButton
import com.rankly.app.ui.components.EmptyState
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.InlineBanner
import com.rankly.app.ui.components.MeterBar
import com.rankly.app.ui.components.PoorksScaffold
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.StatChip
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.rememberImagePicker
import com.rankly.app.ui.components.TypeChip
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

/**
 * Pagina di riepilogo di un soggetto: Totale medio del gruppo, medie per categoria, frequenza
 * dei bonus, il proprio voto e il Social Notes Wall. L'Amministratore può eliminare il soggetto.
 */
@Composable
fun SubjectDetailScreen(
    board: GroupBoard,
    entry: RankedSubject,
    deviceId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onRate: () -> Unit,
    onDelete: () -> Unit,
    onEdit: (name: String, subtitle: String, avatar: String?, sourceUrl: String?) -> Unit
) {
    val group = board.group
    val config = group.scoring
    val subject = entry.subject
    val ratings = board.ratingsFor(subject.id.orEmpty())
    val myRating = ratings.firstOrNull { it.userId == deviceId }
    val notes = ratings.filter { !it.note.isNullOrBlank() }
    val isAdmin = group.isAdmin(deviceId)
    val canEdit = isAdmin || subject.createdByUserId == deviceId
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }

    PoorksScaffold(
        title = "Dettaglio valutazione",
        subtitle = group.name,
        onBack = onBack,
        actions = {
            if (canEdit) {
                CircleIconButton(
                    icon = Icons.Filled.Edit,
                    contentDescription = "Modifica soggetto",
                    onClick = { editing = true },
                    enabled = !isSubmitting
                )
            }
            if (isAdmin) {
                CircleIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Elimina soggetto",
                    onClick = { confirmDelete = true },
                    enabled = !isSubmitting,
                    tint = PoorksColors.Error
                )
            }
        },
        bottomBar = {
            BottomActionBar {
                GradientButton(
                    text = if (myRating == null) "VOTA ORA ⭐" else "MODIFICA IL TUO VOTO",
                    onClick = onRate,
                    icon = if (myRating == null) Icons.Filled.Star else Icons.Filled.Edit,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero") { SubjectHero(entry = entry, config = config) }
            item(key = "breakdown") { BreakdownCard(stats = entry.stats, config = config) }
            if (myRating != null) {
                item(key = "mine") { MyVoteCard(rating = myRating, config = config) }
            }
            item(key = "wall-title") { SectionTitle(text = "💬 Note del gruppo (${notes.size})") }
            when {
                !group.commentsEnabled -> item(key = "comments-off") {
                    InlineBanner(message = "L'Amministratore ha disattivato i commenti in questo gruppo.", tone = BannerTone.Info)
                }
                notes.isEmpty() -> item(key = "no-notes") {
                    EmptyState(emoji = "💬", title = "Ancora nessuna nota", message = "Vota e lascia il primo commento!")
                }
                else -> items(notes, key = { it.id ?: "${it.userId}-${it.updatedAt}" }) { rating ->
                    NoteCard(
                        rating = rating,
                        config = config,
                        isOwn = rating.userId == deviceId,
                        author = board.members.firstOrNull { it.userId == rating.userId }
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Elimina", color = PoorksColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Annulla", color = PoorksColors.TextSecondary) }
            },
            title = { Text("Eliminare ${subject.name}?") },
            text = { Text("Verranno eliminati anche tutti i voti e le note del gruppo su questo soggetto.") },
            containerColor = PoorksColors.Card,
            titleContentColor = PoorksColors.TextPrimary,
            textContentColor = PoorksColors.TextSecondary
        )
    }

    if (editing) {
        SubjectEditorDialog(
            subject = subject,
            onDismiss = { editing = false },
            onSave = { name, subtitle, avatar, sourceUrl ->
                editing = false
                onEdit(name, subtitle, avatar, sourceUrl)
            }
        )
    }
}

@Composable
private fun SubjectEditorDialog(
    subject: com.rankly.app.domain.model.SubjectInstance,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String?) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(subject.name) }
    var subtitle by rememberSaveable { mutableStateOf(subject.subtitle.orEmpty()) }
    var avatar by rememberSaveable { mutableStateOf(subject.avatarData) }
    var sourceUrl by rememberSaveable { mutableStateOf(subject.sourceUrl.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val pickAvatar = rememberImagePicker(
        sizePx = ImageCodec.AVATAR_SIZE_PX,
        onImage = { avatar = it },
        onError = { error = it }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                error = when {
                    name.trim().isEmpty() -> "Inserisci il nome del soggetto."
                    sourceUrl.isNotBlank() && !sourceUrl.trim().matches(Regex("^https?://[^\\s]+$")) ->
                        "Il collegamento deve iniziare con http:// oppure https://."
                    else -> null
                }
                if (error == null) onSave(name, subtitle, avatar, sourceUrl)
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
        title = { Text("Modifica soggetto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PoorksAvatar(image = avatar, name = name, size = 64.dp)
                    GhostButton(
                        text = if (avatar == null) "Aggiungi avatar" else "Cambia avatar",
                        onClick = pickAvatar,
                        icon = Icons.Filled.Edit
                    )
                }
                PoorksTextField(
                    value = name,
                    onValueChange = { name = it.take(GroupRules.MAX_SUBJECT_NAME_LENGTH) },
                    label = "Nome"
                )
                PoorksTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it.take(GroupRules.MAX_SUBTITLE_LENGTH) },
                    label = "Contesto"
                )
                PoorksTextField(
                    value = sourceUrl,
                    onValueChange = { sourceUrl = it.take(300) },
                    label = "Fonte o profilo esterno"
                )
                error?.let { Text(text = it, color = PoorksColors.Error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        containerColor = PoorksColors.Card,
        titleContentColor = PoorksColors.TextPrimary,
        textContentColor = PoorksColors.TextSecondary
    )
}

@Composable
private fun SubjectHero(entry: RankedSubject, config: ScoringConfig) {
    val subject = entry.subject
    val stats = entry.stats
    val starred = stats.bonusRates.any { it >= 0.5 }
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        brush = PoorksBrushes.Hero,
        borderBrush = PoorksBrushes.Sunburst,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sunburst(centerFraction = Offset(1f, 0f), rays = 20, alpha = 0.15f)
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypeChip(type = subject.subjectType)
                    entry.position?.let { position ->
                        TagPill(
                            text = "#$position IN CLASSIFICA",
                            color = when (position) {
                                1 -> PoorksColors.Gold
                                2 -> PoorksColors.Silver
                                3 -> PoorksColors.Bronze
                                else -> PoorksColors.TextSecondary
                            }
                        )
                    }
                }
                Text(text = subject.name, color = PoorksColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                if (!subject.avatarData.isNullOrBlank()) {
                    PoorksAvatar(image = subject.avatarData, name = subject.name, size = 72.dp)
                }
                if (!subject.subtitle.isNullOrBlank()) {
                    Text(text = subject.subtitle, color = PoorksColors.TextSecondary, style = MaterialTheme.typography.bodyLarge)
                }
                if (!subject.sourceUrl.isNullOrBlank()) {
                    Text(
                        text = subject.sourceUrl,
                        color = PoorksColors.PinkLight,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = if (stats.hasVotes) ScoreFormat.score(stats.averageTotal) else "–",
                        color = if (starred) PoorksColors.Sun else PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.displayMedium
                    )
                    if (starred) {
                        Text(
                            text = " ★",
                            color = PoorksColors.Sun,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Text(
                        text = "  su ${ScoreFormat.number(config.maxTotal)} max",
                        color = PoorksColors.TextMuted,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Text(
                    text = if (stats.votes == 1) "1 voto" else "${stats.votes} voti",
                    color = PoorksColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun BreakdownCard(stats: SubjectStats, config: ScoringConfig) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Statistiche del gruppo",
            trailing = {
                TagPill(
                    text = "VOTO ${ScoreFormat.score(stats.averageBase)} / " +
                        ScoreFormat.number(config.scoreMax * config.categories.size),
                    color = PoorksColors.PinkLight
                )
            }
        )
        config.categories.forEachIndexed { index, label ->
            val average = stats.categoryAverages.getOrElse(index) { 0.0 }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = label,
                        color = PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${ScoreFormat.score(average)} / ${ScoreFormat.number(config.scoreMax)}",
                        color = PoorksColors.TextSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                MeterBar(fraction = if (config.scoreMax > 0.0) (average / config.scoreMax).toFloat() else 0f)
            }
        }
        config.bonuses.forEachIndexed { index, bonus ->
            val rate = stats.bonusRates.getOrElse(index) { 0.0 }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "✨ Bonus \"${bonus.name}\" (${ScoreFormat.signed(bonus.value)})",
                        color = PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "assegnato dal ${ScoreFormat.percent(rate)}",
                        color = PoorksColors.Sun,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                MeterBar(fraction = rate.toFloat(), brush = PoorksBrushes.Sunburst)
            }
        }
    }
}

@Composable
private fun MyVoteCard(rating: Rating, config: ScoringConfig) {
    val total = ScoreEngine.totalScore(rating, config)
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        color = PoorksColors.PinkContainer.copy(alpha = 0.55f),
        borderColor = PoorksColors.Pink.copy(alpha = 0.5f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Il tuo voto",
                color = PoorksColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (rating.isAnonymous) TagPill(text = "VOTO ANONIMO", color = PoorksColors.TextSecondary)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = ScoreFormat.score(total), color = PoorksColors.Pink, style = MaterialTheme.typography.headlineLarge)
            Text(
                text = " / ${ScoreFormat.number(config.maxTotal)}",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        ChipFlow {
            config.categories.forEachIndexed { index, label ->
                StatChip(label = label, value = ScoreFormat.score(rating.scores.getOrElse(index) { 0.0 }))
            }
            config.bonuses.forEachIndexed { index, bonus ->
                if (index in rating.awardedBonuses) {
                    StatChip(label = "✨ ${bonus.name}", value = ScoreFormat.signed(bonus.value), valueColor = PoorksColors.Sun)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949)
@Composable
private fun SubjectDetailPreview() {
    val board = PreviewData.board
    PoorksTheme {
        SubjectDetailScreen(
            board = board,
            entry = board.entries.first(),
            deviceId = PreviewData.ME,
            isSubmitting = false,
            onBack = {},
            onRate = {},
            onDelete = {},
            onEdit = { _, _, _, _ -> }
        )
    }
}
