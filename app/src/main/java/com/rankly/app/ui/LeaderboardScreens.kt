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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupLeaderboardEntry
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.domain.model.SubjectWithRating

@Composable
fun PersonalLeaderboardScreen(
    state: RanklyUiState,
    nickname: String,
    onNicknameChange: (String) -> Unit,
    onSaveNickname: () -> Unit,
    onRefresh: () -> Unit,
    onCreateSubject: () -> Unit,
    onOpenSubject: (SubjectInstance) -> Unit,
    onJoinOrCreateGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = nickname,
            onValueChange = { onNicknameChange(it.take(50)) },
            label = { Text("Nickname locale") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onSaveNickname) { Text("Salva nickname") }
            OutlinedButton(onClick = onJoinOrCreateGroup) { Text("Gruppi amici") }
            Button(onClick = onCreateSubject) { Text("Nuovo voto") }
        }
        Text("I miei voti", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 8.dp))
        if (state.personalRatings.isEmpty()) {
            Text(
                if (state.isLoading) "Caricamento classifica…" else "Ancora nessun voto personale.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.personalRatings, key = { it.subject.id ?: it.rating.subjectInstanceId }) { item ->
                PersonalRatingCard(item = item, onClick = { onOpenSubject(item.subject) })
            }
        }
    }
}

@Composable
private fun PersonalRatingCard(item: SubjectWithRating, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(item.subject.name, style = MaterialTheme.typography.titleMedium)
                Text("${"%.1f".format(item.rating.totalScore)} / 11", style = MaterialTheme.typography.titleMedium)
            }
            Text("${item.subject.cat1Label}: ${"%.1f".format(item.rating.cat1Score)}  ·  ${item.subject.cat2Label}: ${"%.1f".format(item.rating.cat2Score)}")
            if (item.rating.hasBonus) Text("${item.subject.bonusLabel} +1")
            if (item.rating.isAnonymous) {
                Text("Voto Anonimo", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun GroupLeaderboardScreen(
    group: FriendGroup,
    entries: List<GroupLeaderboardEntry>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreateSubject: () -> Unit,
    onOpenSubject: (SubjectInstance) -> Unit,
    onRateSubject: (SubjectInstance) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(group.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
        Text("Codice invito: ${group.inviteCode}", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
            Button(onClick = onCreateSubject) { Text("Crea soggetto e vota") }
            OutlinedButton(onClick = onRefresh) { Text("Aggiorna") }
        }
        Text("Classifica del gruppo", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        if (entries.isEmpty()) {
            Text(if (isLoading) "Caricamento classifica…" else "Il gruppo non ha ancora soggetti valutati.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(entries, key = { it.subjectInstanceId }) { entry ->
                val subject = SubjectInstance(
                    id = entry.subjectInstanceId,
                    groupId = entry.groupId,
                    name = entry.name,
                    subjectType = entry.subjectType,
                    cat1Label = entry.cat1Label,
                    cat2Label = entry.cat2Label,
                    bonusLabel = entry.bonusLabel,
                    createdByDeviceId = ""
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(entry.name, style = MaterialTheme.typography.titleMedium)
                            Text("${"%.1f".format(entry.avgTotalScore ?: 0.0)} / 11", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${entry.cat1Label}: ${"%.1f".format(entry.avgCat1 ?: 0.0)} / 5  ·  ${entry.cat2Label}: ${"%.1f".format(entry.avgCat2 ?: 0.0)} / 5")
                        Text("${entry.totalVotes} voti")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onOpenSubject(subject) }) { Text("Dettaglio e note") }
                            Button(onClick = { onRateSubject(subject) }) { Text("Vota") }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PersonalLeaderboardPreview() {
    val subject = SubjectInstance(
        id = "preview",
        name = "Esempio",
        subjectType = SubjectType.REAL,
        cat1Label = "Stile",
        cat2Label = "Carisma",
        bonusLabel = "Lode",
        createdByDeviceId = "device"
    )
    PersonalLeaderboardScreen(
        state = RanklyUiState(
            isLoading = false,
            personalRatings = listOf(
                SubjectWithRating(
                    subject,
                    Rating(subjectInstanceId = "preview", deviceId = "device", cat1Score = 4.0, cat2Score = 3.5, hasBonus = true, isAnonymous = true)
                )
            )
        ),
        nickname = "Luca",
        onNicknameChange = {},
        onSaveNickname = {},
        onRefresh = {},
        onCreateSubject = {},
        onOpenSubject = {},
        onJoinOrCreateGroup = {}
    )
}
