package com.rankly.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType

@Composable
fun RatingFormScreen(
    mode: RatingFormMode,
    existingRating: Rating? = null,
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
    val cat1Label = existing?.cat1Label?.takeIf { it.isNotBlank() } ?: group?.cat1Label ?: "Categoria 1"
    val cat2Label = existing?.cat2Label?.takeIf { it.isNotBlank() } ?: group?.cat2Label ?: "Categoria 2"
    val bonusLabel = existing?.bonusLabel?.takeIf { it.isNotBlank() } ?: group?.bonusLabel ?: "Bonus"
    val scaleMax = group?.scaleMax ?: 11.0
    var type by rememberSaveable(mode) { mutableStateOf(existing?.subjectType ?: SubjectType.REAL) }
    var cat1 by rememberSaveable(mode) { mutableFloatStateOf(existingRating?.cat1Score?.toFloat() ?: 2.5f) }
    var cat2 by rememberSaveable(mode) { mutableFloatStateOf(existingRating?.cat2Score?.toFloat() ?: 2.5f) }
    var hasBonus by rememberSaveable(mode) { mutableStateOf(existingRating?.hasBonus ?: false) }
    var anonymous by rememberSaveable(mode) { mutableStateOf(existingRating?.isAnonymous ?: false) }
    var note by rememberSaveable(mode) { mutableStateOf(existingRating?.note.orEmpty()) }
    var validationError by remember(mode) { mutableStateOf<String?>(null) }
    val isCreate = mode == RatingFormMode.Create
    val total = cat1 + cat2 + if (hasBonus) 1f else 0f
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color(0xFFF7F8FC),
        unfocusedTextColor = Color(0xFFE4E8F4),
        disabledTextColor = Color(0xFFC8CFE3),
        focusedLabelColor = Color(0xFFD8FF58),
        unfocusedLabelColor = Color(0xFFAAB3CC),
        focusedBorderColor = Color(0xFFD8FF58),
        unfocusedBorderColor = Color(0xFF68749A),
        disabledBorderColor = Color(0xFF4E5A7A),
        cursorColor = Color(0xFFD8FF58)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1326))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
                shape = androidx.compose.foundation.shape.CircleShape
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("←", color = Color.White, textAlign = TextAlign.Center)
                }
            }
            Text(
                if (isCreate) "Nuova Valutazione" else "Valuta Soggetto",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
        }
        if (group != null) Text("Gruppo: ${group.name}", color = Color(0xFFCBFF3D), style = MaterialTheme.typography.bodyMedium)
        Text(
            "TOTALE: ${"%.1f".format(total)} / ${"%.1f".format(scaleMax)}",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF202B48), RoundedCornerShape(24.dp))
                .padding(vertical = 14.dp),
            textAlign = TextAlign.Center
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(120) },
            label = { Text("Nome soggetto") },
            enabled = isCreate,
            singleLine = true,
            colors = fieldColors,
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
        Text("Categorie impostate dal gruppo", color = Color(0xFFB8C1DD), style = MaterialTheme.typography.labelLarge)
        Text("$cat1Label  ·  $cat2Label", color = Color.White, fontWeight = FontWeight.Bold)
        Text("${bonusLabel.ifBlank { "Bonus" }} (+1)", color = Color(0xFFCBFF3D), style = MaterialTheme.typography.labelLarge)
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
            Switch(
                checked = hasBonus,
                onCheckedChange = { hasBonus = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF171A24),
                    checkedTrackColor = Color(0xFFD8FF58),
                    uncheckedThumbColor = Color(0xFFE4E8F4),
                    uncheckedTrackColor = Color(0xFF4B5775)
                )
            )
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(280) },
            label = { Text("Nota (opzionale)") },
            placeholder = { Text("Massimo 280 caratteri") },
            minLines = 3,
            maxLines = 5,
            colors = fieldColors,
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
            Switch(
                checked = anonymous,
                onCheckedChange = { anonymous = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF171A24),
                    checkedTrackColor = Color(0xFFD8FF58),
                    uncheckedThumbColor = Color(0xFFE4E8F4),
                    uncheckedTrackColor = Color(0xFF4B5775)
                )
            )
        }
        (validationError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                if (isCreate && name.isBlank()) {
                    validationError = "Inserisci il nome del soggetto."
                } else {
                    validationError = null
                    onSubmit(name, type, cat1Label, cat2Label, bonusLabel, cat1.toDouble(), cat2.toDouble(), hasBonus, anonymous, note)
                }
            },
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = Color(0xFFCBFF3D),
                contentColor = Color(0xFF172038)
            ),
            shape = RoundedCornerShape(30.dp)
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
            steps = 9,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFD8FF58),
                activeTrackColor = Color(0xFF9B8AFB),
                inactiveTrackColor = Color(0xFF4B5775),
                activeTickColor = Color(0xFFF7F8FC),
                inactiveTickColor = Color(0xFFCBD2E7)
            )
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
