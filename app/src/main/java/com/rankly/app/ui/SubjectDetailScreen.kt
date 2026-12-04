package com.rankly.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType

@Composable
fun SubjectDetailScreen(
    detail: SubjectDetailData?,
    isLoading: Boolean,
    error: String?,
    currentDeviceId: String,
    onBack: () -> Unit,
    onRate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(Color(0xFF0D1326)).padding(16.dp)) {
        OutlinedButton(onClick = onBack) { Text("←", color = Color.White) }
        Text("Dettaglio valutazione", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        when {
            isLoading && detail == null -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            error != null -> Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            detail != null -> {
                Text(
                    detail.subject.name,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    if (detail.subject.subjectType == SubjectType.REAL) "REALE" else "FANTASIA",
                    color = Color(0xFFCBFF3D),
                    style = MaterialTheme.typography.labelLarge
                )
                GroupScoreSummary(detail)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Note del gruppo", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = onRate) { Text("Vota / aggiorna") }
                }
                val notes = detail.ratings.filter { !it.note.isNullOrBlank() }
                if (notes.isEmpty()) {
                    Text("Non ci sono ancora note per questo soggetto.")
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(notes, key = { it.id ?: "${it.deviceId}-${it.updatedAt}" }) { rating ->
                        NoteCard(
                            rating = rating,
                            isOwn = rating.deviceId == currentDeviceId
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupScoreSummary(detail: SubjectDetailData) {
    val ratings = detail.ratings
    val count = ratings.size
    val averageTotal = ratings.map { it.totalScore }.averageOrZero()
    val averageCat1 = ratings.map { it.cat1Score }.averageOrZero()
    val averageCat2 = ratings.map { it.cat2Score }.averageOrZero()
    val bonusPercent = if (count == 0) 0.0 else ratings.count { it.hasBonus } * 100.0 / count
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Media gruppo: ${"%.1f".format(averageTotal)} / 11", style = MaterialTheme.typography.titleLarge)
            Text("${detail.subject.cat1Label}: ${"%.1f".format(averageCat1)} / 5")
            Text("${detail.subject.cat2Label}: ${"%.1f".format(averageCat2)} / 5")
            Text("${detail.subject.bonusLabel}: ${"%.0f".format(bonusPercent)}% dei voti")
            Text("$count voti", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NoteCard(rating: Rating, isOwn: Boolean) {
    val author = if (rating.isAnonymous) {
        "Utente Anonimo"
    } else {
        rating.authorNickname?.takeIf { it.isNotBlank() } ?: "Membro del gruppo"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text("  ${if (rating.isAnonymous) "?" else author.take(1).uppercase()}  ", modifier = Modifier.padding(vertical = 4.dp))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(author, style = MaterialTheme.typography.titleSmall)
                    rating.updatedAt?.let { Text(it.take(16).replace('T', ' '), style = MaterialTheme.typography.labelSmall) }
                }
            }
            Text(rating.note.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            if (isOwn) Text("Il tuo voto", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun List<Double>.averageOrZero(): Double = if (isEmpty()) 0.0 else average()

@Preview(showBackground = true)
@Composable
private fun SubjectDetailPreview() {
    val subject = SubjectInstance(
        id = "preview",
        name = "Esempio",
        subjectType = SubjectType.REAL,
        cat1Label = "Stile",
        cat2Label = "Carisma",
        bonusLabel = "Lode",
        createdByDeviceId = "device"
    )
    SubjectDetailScreen(
        detail = SubjectDetailData(
            subject,
            listOf(
                Rating(
                    id = "rating",
                    subjectInstanceId = "preview",
                    deviceId = "device",
                    authorNickname = "Luca",
                    cat1Score = 4.0,
                    cat2Score = 4.5,
                    hasBonus = true,
                    note = "Un esempio di nota."
                )
            )
        ),
        isLoading = false,
        error = null,
        currentDeviceId = "device",
        onBack = {},
        onRate = {}
    )
}
