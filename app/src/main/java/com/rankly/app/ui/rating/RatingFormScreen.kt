package com.rankly.app.ui.rating

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.GroupRules
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.domain.model.RatingInput
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.ui.PreviewData
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.BottomActionBar
import com.rankly.app.ui.components.ChoicePill
import com.rankly.app.ui.components.EmptyState
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.MeterBar
import com.rankly.app.ui.components.PoorksScaffold
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.rememberImagePicker
import com.rankly.app.ui.components.ScoreSlider
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.StatChip
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.ToggleRow
import com.rankly.app.ui.components.TypeChip
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

private val ScoreListSaver = listSaver<SnapshotStateList<Double>, Double>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

private val FlagListSaver = listSaver<SnapshotStateList<Boolean>, Boolean>(
    save = { it.toList() },
    restore = { it.toMutableStateList() }
)

/**
 * Pagina Voto.
 *
 * - [RatingFormMode.Create] (tutti i membri): nome, contesto, tipologia, avatar e fonte + primo voto.
 * - [RatingFormMode.Contribute] (Amministratore e Valutatori): nome, tipologia, categorie e bonus sono in
 *   sola lettura; l'utente modifica solo i propri punteggi, la nota e l'anonimato (upsert del voto).
 *
 * Il totale live segue la formula v2: somma delle categorie + somma dei bonus assegnati.
 */
@Composable
fun RatingFormScreen(
    mode: RatingFormMode,
    group: FriendGroup,
    existingRating: Rating?,
    defaultAnonymous: Boolean,
    notes: List<Rating>,
    members: List<GroupMember>,
    deviceId: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmit: (name: String, subtitle: String, type: SubjectType, avatar: String?, sourceUrl: String?, input: RatingInput) -> Unit
) {
    val config = group.scoring
    val existingSubject = (mode as? RatingFormMode.Contribute)?.existingSubject
    val isCreate = mode is RatingFormMode.Create
    val defaultScore = ScoreEngine.snap(config.scoreMax / 2, config.scoreStep, config.scoreMax)

    val scores = rememberSaveable(saver = ScoreListSaver) {
        List(config.categories.size) { index ->
            existingRating?.scores?.getOrNull(index)
                ?.let { ScoreEngine.snap(it, config.scoreStep, config.scoreMax) }
                ?: defaultScore
        }.toMutableStateList()
    }
    val awarded = rememberSaveable(saver = FlagListSaver) {
        List(config.bonuses.size) { index -> existingRating?.awardedBonuses?.contains(index) == true }.toMutableStateList()
    }
    var name by rememberSaveable { mutableStateOf(existingSubject?.name.orEmpty()) }
    var subtitle by rememberSaveable { mutableStateOf(existingSubject?.subtitle.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(existingSubject?.subjectType ?: group.subjectType) }
    var avatar by rememberSaveable { mutableStateOf(existingSubject?.avatarData) }
    var sourceUrl by rememberSaveable { mutableStateOf(existingSubject?.sourceUrl.orEmpty()) }
    var anonymous by rememberSaveable { mutableStateOf(existingRating?.isAnonymous ?: defaultAnonymous) }
    var note by rememberSaveable { mutableStateOf(existingRating?.note.orEmpty()) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val pickAvatar = rememberImagePicker(
        sizePx = ImageCodec.AVATAR_SIZE_PX,
        onImage = { avatar = it },
        onError = { validationError = it }
    )

    // Valori allineati alle categorie correnti del gruppo (robusti a liste salvate di lunghezza diversa).
    val scoreValues = List(config.categories.size) { index -> scores.getOrElse(index) { defaultScore } }
    val awardedIndices = config.bonuses.indices.filter { awarded.getOrElse(it) { false } }.toSet()
    val base = ScoreEngine.baseScore(scoreValues, config)
    val bonusPoints = ScoreEngine.bonusPoints(awardedIndices, config)
    val total = base + bonusPoints

    fun setScore(index: Int, value: Double) {
        while (scores.size <= index) scores.add(defaultScore)
        scores[index] = value
    }

    fun setAwarded(index: Int, value: Boolean) {
        while (awarded.size <= index) awarded.add(false)
        awarded[index] = value
    }

    PoorksScaffold(
        title = if (isCreate) "Nuova valutazione" else "Valuta soggetto",
        subtitle = group.name,
        onBack = onBack,
        actions = {
            when {
                isCreate -> TagPill(text = "NUOVO", color = PoorksColors.Sun)
                existingRating != null -> TagPill(text = "GIÀ VALUTATO", color = PoorksColors.Success)
                else -> TagPill(text = "IN ATTESA", color = PoorksColors.PinkLight)
            }
        },
        bottomBar = {
            BottomActionBar {
                GradientButton(
                    text = "SALVA VALUTAZIONE · ${ScoreFormat.score(total)}",
                    loading = isSubmitting,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val input = RatingInput(
                            scores = scoreValues,
                            awardedBonuses = awardedIndices,
                            anonymous = anonymous,
                            note = if (group.commentsEnabled) note else ""
                        )
                        val error = if (isCreate && name.isBlank()) {
                            "Inserisci il nome del soggetto."
                        } else if (sourceUrl.isNotBlank() && !sourceUrl.trim().matches(Regex("^https?://[^\\s]+$"))) {
                            "Il collegamento deve iniziare con http:// oppure https://."
                        } else {
                            ScoreEngine.validateRating(input.scores, input.awardedBonuses, config)
                        }
                        validationError = error
                        if (error == null) onSubmit(name, subtitle, type, avatar, sourceUrl, input)
                    }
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
            item(key = "total") {
                TotalCard(total = total, base = base, bonusPoints = bonusPoints, config = config)
            }
            item(key = "subject") {
                if (isCreate) {
                    NewSubjectCard(
                        name = name,
                        onNameChange = { name = it.take(GroupRules.MAX_SUBJECT_NAME_LENGTH) },
                        subtitle = subtitle,
                        onSubtitleChange = { subtitle = it.take(GroupRules.MAX_SUBTITLE_LENGTH) },
                        type = type,
                        onTypeChange = { type = it },
                        avatar = avatar,
                        onPickAvatar = pickAvatar,
                        sourceUrl = sourceUrl,
                        onSourceUrlChange = { sourceUrl = it.take(300) }
                    )
                } else if (existingSubject != null) {
                    LockedSubjectCard(subject = existingSubject)
                }
            }
            item(key = "categories-title") {
                SectionTitle(text = "Categorie · somma fino a ${ScoreFormat.number(config.scoreMax * config.categories.size)}")
            }
            itemsIndexed(config.categories, key = { index, _ -> "category-$index" }) { index, label ->
                BentoCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
                    ScoreSlider(
                        label = label,
                        value = scoreValues[index],
                        max = config.scoreMax,
                        step = config.scoreStep,
                        onValueChange = { setScore(index, it) }
                    )
                }
            }
            if (config.bonuses.isNotEmpty()) {
                item(key = "bonus-title") {
                    SectionTitle(text = "Bonus · si sommano dopo la somma")
                }
                itemsIndexed(config.bonuses, key = { index, _ -> "bonus-$index" }) { index, bonus ->
                    ToggleRow(
                        title = "${bonus.name} (${ScoreFormat.signed(bonus.value)})",
                        subtitle = "Punto bonus: si aggiunge alla somma delle categorie.",
                        leading = "✨",
                        checked = index in awardedIndices,
                        onCheckedChange = { setAwarded(index, it) }
                    )
                }
            }
            if (group.commentsEnabled) {
                item(key = "note") {
                    PoorksTextField(
                        value = note,
                        onValueChange = { note = it.take(GroupRules.MAX_NOTE_LENGTH) },
                        label = "Nota (facoltativa)",
                        placeholder = "Scrivi il perché del tuo voto…",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        supportingText = "${note.length}/${GroupRules.MAX_NOTE_LENGTH}"
                    )
                }
            }
            item(key = "anonymous") {
                ToggleRow(
                    title = "Voto anonimo",
                    subtitle = "Nel wall comparirai come \"Utente Anonimo\". Il voto resta nella tua classifica personale.",
                    leading = "🕵️",
                    checked = anonymous,
                    enabled = group.allowAnonymousRatings,
                    onCheckedChange = { anonymous = it }
                )
            }
            validationError?.let { message ->
                item(key = "error") {
                    Text(text = message, color = PoorksColors.Error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!isCreate && group.commentsEnabled) {
                item(key = "wall-title") {
                    SectionTitle(text = "💬 Note del gruppo (${notes.size})")
                }
                if (notes.isEmpty()) {
                    item(key = "wall-empty") {
                        EmptyState(emoji = "💬", title = "Ancora nessuna nota", message = "Lascia il primo commento con il tuo voto!")
                    }
                } else {
                    items(notes, key = { it.id ?: "${it.userId}-${it.updatedAt}" }) { rating ->
                        NoteCard(
                            rating = rating,
                            config = config,
                            isOwn = rating.userId == deviceId,
                            author = members.firstOrNull { it.userId == rating.userId }
                        )
                    }
                }
            }
        }
    }
}

/** Pillola del totale live: Totale = Somma categorie + Bonus, con barra rispetto al massimo. */
@Composable
private fun TotalCard(total: Double, base: Double, bonusPoints: Double, config: ScoringConfig) {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        brush = PoorksBrushes.Hero,
        borderBrush = PoorksBrushes.Sunburst,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sunburst(centerFraction = Offset(0.95f, 0.05f), rays = 18, alpha = 0.14f)
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "TOTALE CALCOLATO", color = PoorksColors.Sun, style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = ScoreFormat.score(total),
                        color = PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.displayMedium
                    )
                    Text(
                        text = " / ${ScoreFormat.number(config.maxTotal)}",
                        color = PoorksColors.TextMuted,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip(
                        label = "Voto",
                        value = "${ScoreFormat.score(base)} / ${ScoreFormat.number(config.scoreMax * config.categories.size)}"
                    )
                    if (config.bonuses.isNotEmpty()) {
                        StatChip(label = "Bonus", value = ScoreFormat.signed(bonusPoints), valueColor = PoorksColors.Sun)
                    }
                }
                MeterBar(
                    fraction = ScoreEngine.normalized(total, config).toFloat(),
                    brush = PoorksBrushes.Sunburst
                )
            }
        }
    }
}

@Composable
private fun NewSubjectCard(
    name: String,
    onNameChange: (String) -> Unit,
    subtitle: String,
    onSubtitleChange: (String) -> Unit,
    type: SubjectType,
    onTypeChange: (SubjectType) -> Unit,
    avatar: String?,
    onPickAvatar: () -> Unit,
    sourceUrl: String,
    onSourceUrlChange: (String) -> Unit
) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(text = "Nuovo soggetto")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PoorksAvatar(image = avatar, name = "Soggetto", size = 72.dp)
            GhostButton(
                text = if (avatar == null) "Aggiungi avatar" else "Cambia avatar",
                onClick = onPickAvatar,
                icon = Icons.Filled.Edit
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ChoicePill(
                text = "🎬 Fantasia",
                selected = type == SubjectType.FICTIONAL,
                onClick = { onTypeChange(SubjectType.FICTIONAL) },
                enabled = false,
                modifier = Modifier.weight(1f)
            )
            ChoicePill(
                text = "👤 Persona reale",
                selected = type == SubjectType.REAL,
                onClick = { onTypeChange(SubjectType.REAL) },
                enabled = false,
                modifier = Modifier.weight(1f)
            )
        }
        PoorksTextField(
            value = name,
            onValueChange = onNameChange,
            label = "Nome soggetto",
            placeholder = if (type == SubjectType.FICTIONAL) "Es. Walter White" else "Es. Keanu Reeves"
        )
        PoorksTextField(
            value = sourceUrl,
            onValueChange = onSourceUrlChange,
            label = "Fonte o profilo esterno (facoltativo)",
            placeholder = "https://..."
        )
        PoorksTextField(
            value = subtitle,
            onValueChange = onSubtitleChange,
            label = "Contesto (facoltativo)",
            placeholder = if (type == SubjectType.FICTIONAL) "Es. Breaking Bad" else "Es. Attore"
        )
        Text(
            text = "Categorie e bonus sono quelli del gruppo e saranno uguali per tutti i votanti.",
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/** Soggetto esistente: informazioni bloccate (enabled = false con lucchetto). */
@Composable
private fun LockedSubjectCard(subject: SubjectInstance) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeChip(type = subject.subjectType)
            Spacer(Modifier.weight(1f))
            TagPill(text = "SOLA LETTURA", icon = Icons.Filled.Lock, color = PoorksColors.TextSecondary)
        }
        PoorksTextField(
            value = subject.name,
            onValueChange = {},
            label = "Nome soggetto",
            enabled = false,
            leadingIcon = Icons.Filled.Lock
        )
        if (!subject.subtitle.isNullOrBlank()) {
            PoorksTextField(
                value = subject.subtitle,
                onValueChange = {},
                label = "Contesto",
                enabled = false,
                leadingIcon = Icons.Filled.Lock
            )
        }
        if (!subject.avatarData.isNullOrBlank()) {
            PoorksAvatar(image = subject.avatarData, name = subject.name, size = 72.dp)
        }
        if (!subject.sourceUrl.isNullOrBlank()) {
            PoorksTextField(
                value = subject.sourceUrl,
                onValueChange = {},
                label = "Fonte o profilo esterno",
                enabled = false
            )
        }
        Text(
            text = "Nome, tipologia, categorie e bonus sono fissati dall'Amministratore.",
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Start
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949)
@Composable
private fun ContributeRatingPreview() {
    val board = PreviewData.board
    val subject = board.entries.first().subject
    PoorksTheme {
        RatingFormScreen(
            mode = RatingFormMode.Contribute(subject),
            group = board.group,
            existingRating = board.myRating(subject.id.orEmpty(), PreviewData.ME),
            defaultAnonymous = false,
            notes = board.ratingsFor(subject.id.orEmpty()).filter { !it.note.isNullOrBlank() },
            members = board.members,
            deviceId = PreviewData.ME,
            isSubmitting = false,
            onBack = {},
            onSubmit = { _, _, _, _, _, _ -> }
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949)
@Composable
private fun CreateRatingPreview() {
    PoorksTheme {
        RatingFormScreen(
            mode = RatingFormMode.Create,
            group = PreviewData.group,
            existingRating = null,
            defaultAnonymous = false,
            notes = emptyList(),
            members = emptyList(),
            deviceId = PreviewData.ADMIN,
            isSubmitting = false,
            onBack = {},
            onSubmit = { _, _, _, _, _, _ -> }
        )
    }
}
