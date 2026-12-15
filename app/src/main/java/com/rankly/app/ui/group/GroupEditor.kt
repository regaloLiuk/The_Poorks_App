package com.rankly.app.ui.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.BonusDefinition
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupDraft
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.ChoicePill
import com.rankly.app.ui.components.CircleIconButton
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.GroupLogo
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.ToggleRow
import com.rankly.app.ui.components.ValueStepper
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors

/**
 * Stato modificabile della configurazione di un gruppo, sopravvive alla rotazione tramite [Saver].
 * Usato sia in creazione (onboarding) sia nella gestione gruppo dell'Amministratore.
 */
@Stable
class GroupEditorState(
    name: String,
    logo: String?,
    subjectType: SubjectType,
    allowAnonymousRatings: Boolean,
    countAnonymousInResults: Boolean,
    categories: List<String>,
    scoreMaxText: String,
    scoreStep: Double,
    bonuses: List<BonusDefinition>,
    commentsEnabled: Boolean
) {
    var name by mutableStateOf(name)
    var logo by mutableStateOf(logo)
    var subjectType by mutableStateOf(subjectType)
    var allowAnonymousRatings by mutableStateOf(allowAnonymousRatings)
    var countAnonymousInResults by mutableStateOf(countAnonymousInResults)
    val categories = categories.toMutableStateList()
    var scoreMaxText by mutableStateOf(scoreMaxText)
    var scoreStep by mutableDoubleStateOf(scoreStep)
    val bonuses = bonuses.toMutableStateList()
    var commentsEnabled by mutableStateOf(commentsEnabled)

    val scoreMax: Double
        get() = scoreMaxText.toDoubleOrNull() ?: 0.0

    fun toDraft(): GroupDraft = GroupDraft(
        name = name,
        logo = logo,
        subjectType = subjectType,
        allowAnonymousRatings = allowAnonymousRatings,
        countAnonymousInResults = countAnonymousInResults,
        categories = categories.toList(),
        scoreMax = scoreMax,
        scoreStep = scoreStep,
        bonuses = bonuses.toList(),
        commentsEnabled = commentsEnabled
    )

    companion object {
        /** Valori iniziali: per un nuovo gruppo propone due categorie vuote, scala 0–10 e la "Lode" +1. */
        fun from(group: FriendGroup?): GroupEditorState = if (group == null) {
            GroupEditorState(
                name = "",
                logo = null,
                subjectType = SubjectType.FICTIONAL,
                allowAnonymousRatings = true,
                countAnonymousInResults = true,
                categories = listOf("", ""),
                scoreMaxText = "10",
                scoreStep = 0.5,
                bonuses = listOf(BonusDefinition(name = "Lode", value = 1.0)),
                commentsEnabled = true
            )
        } else {
            GroupEditorState(
                name = group.name,
                logo = group.logoUri,
                subjectType = group.subjectType,
                allowAnonymousRatings = group.allowAnonymousRatings,
                countAnonymousInResults = group.countAnonymousInResults,
                categories = group.categories,
                scoreMaxText = group.scoreMax.toLong().toString(),
                scoreStep = group.scoreStep,
                bonuses = group.bonuses,
                commentsEnabled = group.commentsEnabled
            )
        }

        val Saver: Saver<GroupEditorState, Any> = listSaver<GroupEditorState, Any>(
            save = { state ->
                listOf(
                    state.name,
                    state.logo.orEmpty(),
                    state.subjectType.name,
                    state.allowAnonymousRatings,
                    state.countAnonymousInResults,
                    ArrayList(state.categories),
                    state.scoreMaxText,
                    state.scoreStep,
                    ArrayList(state.bonuses.map { "${it.value}|${it.name}" }),
                    state.commentsEnabled
                )
            },
            restore = { values ->
                @Suppress("UNCHECKED_CAST")
                val categories = values[5] as List<String>
                @Suppress("UNCHECKED_CAST")
                val encodedBonuses = values[8] as List<String>
                GroupEditorState(
                    name = values[0] as String,
                    logo = (values[1] as String).ifBlank { null },
                    subjectType = SubjectType.valueOf(values[2] as String),
                    allowAnonymousRatings = values[3] as Boolean,
                    countAnonymousInResults = values[4] as Boolean,
                    categories = categories,
                    scoreMaxText = values[6] as String,
                    scoreStep = values[7] as Double,
                    bonuses = encodedBonuses.map { encoded ->
                        BonusDefinition(
                            name = encoded.substringAfter('|'),
                            value = encoded.substringBefore('|').toDoubleOrNull() ?: 1.0
                        )
                    },
                    commentsEnabled = values[9] as Boolean
                )
            }
        )
    }
}

/**
 * Editor della configurazione di voto: identità, categorie (1–5), scala (0..max, passo 0,5 o 1),
 * bonus (0–3, con nome e valore) e commenti. Con [structureLocked] restano modificabili solo
 * i nomi, il logo e i commenti.
 */
@Composable
fun GroupConfigEditor(
    state: GroupEditorState,
    structureLocked: Boolean,
    onPickLogo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IdentityCard(state = state, onPickLogo = onPickLogo)
        SubjectTypeCard(state = state, locked = structureLocked)
        AnonymousPolicyCard(state = state, locked = structureLocked)
        CategoriesCard(state = state, structureLocked = structureLocked)
        ScaleCard(state = state, structureLocked = structureLocked)
        BonusesCard(state = state, structureLocked = structureLocked)
        ToggleRow(
            title = "Commenti nelle valutazioni",
            subtitle = "I membri possono lasciare una nota fino a ${GroupRules.MAX_NOTE_LENGTH} caratteri.",
            leading = "💬",
            checked = state.commentsEnabled,
            onCheckedChange = { state.commentsEnabled = it }
        )
        SummaryCard(state = state)
    }
}

@Composable
private fun SubjectTypeCard(state: GroupEditorState, locked: Boolean) {
        BentoCard(modifier = Modifier.fillMaxWidth()) {
            SectionTitle(text = "Tipologia dei soggetti")
            Text(
                text = "Tutti i soggetti proposti dovranno rispettare questa scelta.",
                color = PoorksColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ChoicePill(
                    text = "Persone reali",
                    selected = state.subjectType == SubjectType.REAL,
                    onClick = { state.subjectType = SubjectType.REAL },
                    enabled = !locked,
                    modifier = Modifier.weight(1f)
                )
                ChoicePill(
                    text = "Personaggi di fantasia",
                    selected = state.subjectType == SubjectType.FICTIONAL,
                    onClick = { state.subjectType = SubjectType.FICTIONAL },
                    enabled = !locked,
                    modifier = Modifier.weight(1f)
                )
            }
        }
}

@Composable
private fun AnonymousPolicyCard(state: GroupEditorState, locked: Boolean) {
        BentoCard(modifier = Modifier.fillMaxWidth()) {
            SectionTitle(text = "Voti anonimi")
            ToggleRow(
                title = "Accetta votazioni anonime",
                subtitle = "La scelta può essere effettuata in ogni singola votazione.",
                leading = "🕵️",
                checked = state.allowAnonymousRatings,
                onCheckedChange = { state.allowAnonymousRatings = it },
                enabled = !locked
            )
            ToggleRow(
                title = "Includi gli anonimi nel risultato",
                subtitle = "Determina se i voti anonimi influenzano classifiche e medie.",
                leading = "📊",
                checked = state.countAnonymousInResults,
                onCheckedChange = { state.countAnonymousInResults = it },
                enabled = !locked && state.allowAnonymousRatings
            )
    }
}

@Composable
private fun IdentityCard(state: GroupEditorState, onPickLogo: () -> Unit) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GroupLogo(logo = state.logo, name = state.name.ifBlank { "Nuovo gruppo" }, size = 76.dp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Logo del gruppo", color = PoorksColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(
                        text = if (state.logo == null) "Carica" else "Cambia",
                        onClick = onPickLogo,
                        icon = Icons.Filled.Edit
                    )
                    if (state.logo != null) {
                        GhostButton(text = "Rimuovi", onClick = { state.logo = null }, color = PoorksColors.Error)
                    }
                }
            }
        }
        PoorksTextField(
            value = state.name,
            onValueChange = { state.name = it.take(GroupRules.MAX_GROUP_NAME_LENGTH) },
            label = "Nome del gruppo",
            placeholder = "Es. Cinefili & Serie TV",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CategoriesCard(state: GroupEditorState, structureLocked: Boolean) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Categorie da votare",
            trailing = { CounterPill(current = state.categories.size, max = GroupRules.MAX_CATEGORIES, locked = structureLocked) }
        )
        Text(
            text = "Il voto è la somma delle categorie.",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        state.categories.forEachIndexed { index, category ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PoorksTextField(
                    value = category,
                    onValueChange = { state.categories[index] = it.take(GroupRules.MAX_LABEL_LENGTH) },
                    label = "Categoria ${index + 1}",
                    placeholder = if (index == 0) "Es. Recitazione" else "Es. Carisma",
                    modifier = Modifier.weight(1f)
                )
                if (!structureLocked && state.categories.size > GroupRules.MIN_CATEGORIES) {
                    CircleIconButton(
                        icon = Icons.Filled.Delete,
                        contentDescription = "Rimuovi categoria ${index + 1}",
                        onClick = { state.categories.removeAt(index) },
                        tint = PoorksColors.Error
                    )
                }
            }
        }
        if (!structureLocked && state.categories.size < GroupRules.MAX_CATEGORIES) {
            GhostButton(
                text = "Aggiungi categoria",
                onClick = { state.categories.add("") },
                icon = Icons.Filled.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScaleCard(state: GroupEditorState, structureLocked: Boolean) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Scala di voto",
            trailing = if (structureLocked) {
                { TagPill(text = "BLOCCATA", icon = Icons.Filled.Lock, color = PoorksColors.Sun) }
            } else {
                null
            }
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PoorksTextField(
                value = state.scoreMaxText,
                onValueChange = { value -> state.scoreMaxText = value.filter { it.isDigit() }.take(3) },
                label = "Voto massimo",
                supportingText = "Da 1 a 100",
                enabled = !structureLocked,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Passo", color = PoorksColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GroupRules.ALLOWED_STEPS.forEach { step ->
                        ChoicePill(
                            text = ScoreFormat.number(step),
                            selected = state.scoreStep == step,
                            onClick = { state.scoreStep = step },
                            enabled = !structureLocked
                        )
                    }
                }
            }
        }
        Text(
            text = "Ogni categoria si vota da 0 a ${ScoreFormat.number(state.scoreMax)} a passi di ${ScoreFormat.number(state.scoreStep)}.",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun BonusesCard(state: GroupEditorState, structureLocked: Boolean) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Bonus",
            trailing = { CounterPill(current = state.bonuses.size, max = GroupRules.MAX_BONUSES, locked = structureLocked) }
        )
        Text(
            text = "I bonus non fanno media: si sommano al voto finale (es. 9 + Lode = 10).",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        state.bonuses.forEachIndexed { index, bonus ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PoorksTextField(
                    value = bonus.name,
                    onValueChange = { name -> state.bonuses[index] = state.bonuses[index].copy(name = name.take(GroupRules.MAX_LABEL_LENGTH)) },
                    label = "Nome bonus ${index + 1}",
                    placeholder = "Es. Iconico, Plot Twist, Effetto Wow",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Valore",
                        color = PoorksColors.TextSecondary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    ValueStepper(
                        value = bonus.value,
                        onValueChange = { value -> state.bonuses[index] = state.bonuses[index].copy(value = value) },
                        step = GroupRules.BONUS_STEP,
                        min = GroupRules.BONUS_STEP,
                        max = state.scoreMax.coerceAtLeast(GroupRules.BONUS_STEP),
                        enabled = !structureLocked
                    )
                    if (!structureLocked) {
                        CircleIconButton(
                            icon = Icons.Filled.Delete,
                            contentDescription = "Rimuovi bonus ${index + 1}",
                            onClick = { state.bonuses.removeAt(index) },
                            tint = PoorksColors.Error
                        )
                    }
                }
            }
        }
        if (state.bonuses.isEmpty()) {
            Text(
                text = "Nessun bonus: il totale coincide con il voto.",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (!structureLocked && state.bonuses.size < GroupRules.MAX_BONUSES) {
            GhostButton(
                text = "Aggiungi bonus",
                onClick = { state.bonuses.add(BonusDefinition(name = "", value = 1.0)) },
                icon = Icons.Filled.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SummaryCard(state: GroupEditorState) {
    val maxBonus = state.bonuses.sumOf { it.value }
    BentoCard(modifier = Modifier.fillMaxWidth(), brush = PoorksBrushes.Hero) {
        Text(text = "ANTEPRIMA", color = PoorksColors.Sun, style = MaterialTheme.typography.labelMedium)
        Text(
            text = "Voto: somma di ${state.categories.size} " +
                "${if (state.categories.size == 1) "categoria" else "categorie"} " +
                "da 0 a ${ScoreFormat.number(state.scoreMax)}",
            color = PoorksColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = if (state.bonuses.isEmpty()) {
                "Totale massimo: ${ScoreFormat.number(state.scoreMax * state.categories.size)}"
            } else {
                "Totale massimo: ${ScoreFormat.number(state.scoreMax * state.categories.size)} + " +
                    "${ScoreFormat.number(maxBonus)} di bonus = " +
                    ScoreFormat.number(state.scoreMax * state.categories.size + maxBonus)
            },
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun CounterPill(current: Int, max: Int, locked: Boolean) {
    if (locked) {
        TagPill(text = "BLOCCATE", icon = Icons.Filled.Lock, color = PoorksColors.Sun)
    } else {
        TagPill(text = "$current/$max", color = PoorksColors.TextSecondary)
    }
}
