package com.rankly.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType

@Composable
fun RatingFormScreen(
    mode: RatingFormMode,
    group: FriendGroup?,
    isSubmitting: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (
        name: String,
        type: SubjectType,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        cat1: Double,
        cat2: Double,
        hasBonus: Boolean,
        anonymous: Boolean,
        note: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val existing = (mode as? RatingFormMode.Contribute)?.existingSubject
    var name by rememberSaveable(mode) { mutableStateOf(existing?.name.orEmpty()) }
    var cat1Label by rememberSaveable(mode) { mutableStateOf(existing?.cat1Label.orEmpty()) }
    var cat2Label by rememberSaveable(mode) { mutableStateOf(existing?.cat2Label.orEmpty()) }
    var bonusLabel by rememberSaveable(mode) { mutableStateOf(existing?.bonusLabel.orEmpty()) }
    var type by rememberSaveable(mode) { mutableStateOf(existing?.subjectType ?: SubjectType.REAL) }
    var cat1 by rememberSaveable(mode) { mutableFloatStateOf(2.5f) }
    var cat2 by rememberSaveable(mode) { mutableFloatStateOf(2.5f) }
    var hasBonus by rememberSaveable(mode) { mutableStateOf(false) }
    var anonymous by rememberSaveable(mode) { mutableStateOf(false) }
    var note by rememberSaveable(mode) { mutableStateOf("") }
    var validationError by remember(mode) { mutableStateOf<String?>(null) }
    val isCreate = mode == RatingFormMode.Create
    val total = cat1 + cat2 + if (hasBonus) 1f else 0f

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBack) { Text("← Indietro") }
        Text(
            if (isCreate) "Nuovo soggetto" else "Il tuo voto",
            style = MaterialTheme.typography.headlineSmall
        )
        if (group != null) Text("Gruppo: ${group.name}", style = MaterialTheme.typography.bodyMedium)
        Text("Punteggio: ${"%.1f".format(total)} / 11", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(120) },
            label = { Text("Nome soggetto") },
            readOnly = !isCreate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (isCreate) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (type == SubjectType.REAL) {
                    Button(onClick = { type = SubjectType.REAL }) { Text("Reale") }
                } else {
                    OutlinedButton(onClick = { type = SubjectType.REAL }) { Text("Reale") }
                }
                if (type == SubjectType.FICTIONAL) {
                    Button(onClick = { type = SubjectType.FICTIONAL }) { Text("Fantasia") }
                } else {
                    OutlinedButton(onClick = { type = SubjectType.FICTIONAL }) { Text("Fantasia") }
                }
            }
        } else {
            Text(
                if (existing?.subjectType == SubjectType.REAL) "Soggetto reale" else "Personaggio di fantasia",
                style = MaterialTheme.typography.labelLarge
            )
        }
        OutlinedTextField(
            cat1Label,
            { cat1Label = it.take(50) },
            label = { Text("Etichetta categoria 1") },
            readOnly = !isCreate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            cat2Label,
            { cat2Label = it.take(50) },
            label = { Text("Etichetta categoria 2") },
            readOnly = !isCreate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            bonusLabel,
            { bonusLabel = it.take(50) },
            label = { Text("Etichetta bonus (+1)") },
            readOnly = !isCreate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ScoreInput(label = cat1Label.ifBlank { "Categoria 1" }, value = cat1) {
            cat1 = (it * 2).toInt() / 2f
        }
        ScoreInput(label = cat2Label.ifBlank { "Categoria 2" }, value = cat2) {
            cat2 = (it * 2).toInt() / 2f
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${bonusLabel.ifBlank { "Bonus" }} (+1)")
            Switch(checked = hasBonus, onCheckedChange = { hasBonus = it })
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(280) },
            label = { Text("Nota (opzionale)") },
            placeholder = { Text("Massimo 280 caratteri") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Text("${note.length}/280", modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Voto anonimo", style = MaterialTheme.typography.titleSmall)
                Text("Il voto resta nella tua classifica personale.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = anonymous, onCheckedChange = { anonymous = it })
        }
        (validationError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                if (isCreate && (name.isBlank() || cat1Label.isBlank() || cat2Label.isBlank() || bonusLabel.isBlank())) {
                    validationError = "Inserisci il nome del soggetto e tutte le etichette."
                } else {
                    validationError = null
                    onSubmit(name, type, cat1Label, cat2Label, bonusLabel, cat1.toDouble(), cat2.toDouble(), hasBonus, anonymous, note)
                }
            },
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isSubmitting) "Salvataggio…" else "Salva voto · ${"%.1f".format(total)}/11")
        }
    }
}

@Composable
private fun ScoreInput(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text("%.1f / 5".format(value), style = MaterialTheme.typography.titleSmall)
        }
        Slider(
            value = value,
            onValueChange = { onValueChange((it * 2).toInt() / 2f) },
            valueRange = 0f..5f,
            steps = 9
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateRatingPreview() {
    RatingFormScreen(
        mode = RatingFormMode.Create,
        group = null,
        isSubmitting = false,
        error = null,
        onBack = {},
        onSubmit = { _, _, _, _, _, _, _, _, _, _ -> }
    )
}

@Preview(showBackground = true)
@Composable
private fun ContributeRatingPreview() {
    val subject = SubjectInstance(
        id = "preview",
        name = "Esempio",
        subjectType = SubjectType.FICTIONAL,
        cat1Label = "Stile",
        cat2Label = "Carisma",
        bonusLabel = "Lode",
        createdByDeviceId = "device"
    )
    RatingFormScreen(
        mode = RatingFormMode.Contribute(subject),
        group = null,
        isSubmitting = false,
        error = null,
        onBack = {},
        onSubmit = { _, _, _, _, _, _, _, _, _, _ -> }
    )
}
