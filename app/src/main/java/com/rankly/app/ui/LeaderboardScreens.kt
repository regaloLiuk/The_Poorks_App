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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupLeaderboardEntry
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.domain.model.SubjectWithRating
import com.rankly.app.domain.model.GroupMember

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
    groups: List<FriendGroup>,
    selectedGroupIndex: Int,
    onSelectGroup: (Int) -> Unit,
    currentDeviceId: String,
    members: List<GroupMember>,
    entries: List<GroupLeaderboardEntry>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCreateSubject: () -> Unit,
    onOpenSubject: (SubjectInstance) -> Unit,
    onRateSubject: (SubjectInstance) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf("TUTTI") }
    val filteredEntries = entries.filter { entry ->
        val matchesSearch = searchQuery.isBlank() ||
            entry.name.contains(searchQuery, ignoreCase = true) ||
            entry.cat1Label.contains(searchQuery, ignoreCase = true) ||
            entry.cat2Label.contains(searchQuery, ignoreCase = true)
        val matchesType = selectedType == "TUTTI" ||
            (selectedType == "FANTASIA" && entry.subjectType == SubjectType.FICTIONAL) ||
            (selectedType == "REALI" && entry.subjectType == SubjectType.REAL)
        matchesSearch && matchesType
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1326))
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LocalImage(uri = group.logoUri.orEmpty(), modifier = Modifier.size(52.dp))
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(group.name.uppercase(), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Codice: ${group.inviteCode}", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.labelMedium)
                Text(
                    if (group.createdByDeviceId == currentDeviceId) "[ADMIN]" else "[VALUTATORE]",
                    color = if (group.createdByDeviceId == currentDeviceId) Color(0xFFEED36C) else Color(0xFF9DA8C5),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }

        if (groups.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                groups.forEach { candidate ->
                    val index = groups.indexOf(candidate)
                    OutlinedButton(
                        onClick = { onSelectGroup(index) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (index == selectedGroupIndex) "${candidate.name}  •  Attivo" else candidate.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        StoriesRow(members = members, isLoading = isLoading)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it.take(80) },
            label = { Text("Cerca soggetto o categoria") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("TUTTI", "FANTASIA", "REALI").forEach { type ->
                if (selectedType == type) {
                    Button(onClick = { selectedType = type }) { Text(type) }
                } else {
                    OutlinedButton(onClick = { selectedType = type }) { Text(type) }
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440))
            ) {
                Text(
                    if (isLoading) "Caricamento classifica…" else "Nessun soggetto corrisponde ai filtri.",
                    color = Color(0xFFB8C1DD),
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(filteredEntries, key = { it.subjectInstanceId }) { entry ->
                val position = entries.indexOf(entry) + 1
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
                LeaderboardCard(
                    position = position,
                    entry = entry,
                    onClick = { onOpenSubject(subject) },
                    onRate = { onRateSubject(subject) }
                )
            }
        }
    }
}

@Composable
private fun StoriesRow(members: List<GroupMember> = emptyList(), isLoading: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        if (members.isEmpty()) {
            Text(
                if (isLoading) "Caricamento partecipanti…" else "Nessun partecipante",
                color = Color(0xFF9DA8C5),
                style = MaterialTheme.typography.labelMedium
            )
        } else {
            val colors = listOf(Color(0xFFCBFF3D), Color(0xFF9B8AFB), Color(0xFF56C7FF), Color(0xFFFF7BA7))
            members.take(5).forEachIndexed { index, member ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF202B48), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            member.nickname.take(1).uppercase(),
                            color = colors[index % colors.size],
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        member.nickname,
                        color = if (member.isAdmin) Color(0xFFEED36C) else Color(0xFFDDE3F5),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.isAdmin) {
                        Text("[ADMIN]", color = Color(0xFFEED36C), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardCard(
    position: Int,
    entry: GroupLeaderboardEntry,
    onClick: () -> Unit,
    onRate: () -> Unit
) {
    val medal = when (position) {
        1 -> Color(0xFFEED36C)
        2 -> Color(0xFFC5CFDE)
        3 -> Color(0xFFD99A66)
        else -> Color(0xFF313C61)
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (position == 1) medal else Color(0xFF303B64))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(medal),
                contentAlignment = Alignment.Center
            ) { Text("#$position", color = if (position <= 3) Color(0xFF172038) else Color.White, fontWeight = FontWeight.Black) }
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (entry.subjectType == SubjectType.REAL) "REALE" else "FANTASIA", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.labelSmall)
                Text(
                    "V: ${entry.totalVotes}  C1: ${"%.1f".format(entry.avgCat1 ?: 0.0)}  C2: ${"%.1f".format(entry.avgCat2 ?: 0.0)}  +B: ${"%.0f".format(entry.bonusPercentage ?: 0.0)}%",
                    color = Color(0xFFB8C1DD),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text(
                "${"%.1f".format(entry.avgTotalScore ?: 0.0)}",
                color = medal,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun PendingSubjectsScreen(
    subjects: List<SubjectInstance>,
    groups: List<FriendGroup>,
    onOpenSubject: (SubjectInstance) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(Color(0xFF0D1326)).padding(horizontal = 16.dp)) {
        Text("DA VALUTARE", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
        Text("${subjects.size} soggetti da votare", color = Color(0xFFCBFF3D), style = MaterialTheme.typography.titleMedium)
        StoriesRow(isLoading = false)
        if (subjects.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("✓", color = Color(0xFFCBFF3D), style = MaterialTheme.typography.displaySmall)
                    Text("Hai votato tutti i soggetti!", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Attendi le prossime proposte dell'Amministratore", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            items(subjects, key = { it.id ?: it.name }) { subject ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(subject.name, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${subject.cat1Label} · ${subject.cat2Label}",
                            color = Color(0xFFB8C1DD),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("Inserito da Admin", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.labelSmall)
                        Button(
                            onClick = { onOpenSubject(subject) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFCBFF3D), contentColor = Color(0xFF172038)),
                            shape = RoundedCornerShape(30.dp)
                        ) { Text("VOTA ORA ★", fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    }
}

@Composable
fun GroupInfoScreen(
    group: FriendGroup?,
    deviceId: String,
    onLeave: (FriendGroup) -> Unit,
    onJoinOrCreate: () -> Unit,
    onManage: (FriendGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().background(Color(0xFF0D1326)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Gruppo Voto", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        if (group == null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nessun gruppo selezionato.")
                    Button(onClick = onJoinOrCreate) { Text("Crea o unisciti") }
                }
            }
        } else {
            val isAdmin = group.createdByDeviceId == deviceId
            Card(modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(if (isAdmin) "[ADMIN]" else "[VALUTATORE]", color = if (isAdmin) Color(0xFFEED36C) else Color(0xFF9DA8C5))
                    Text("Codice invito: ${group.inviteCode}", color = Color(0xFFCBFF3D), fontWeight = FontWeight.Bold)
                    Text("Identità amministratore: ${group.createdByDeviceId.take(8)}…", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (isAdmin) {
                OutlinedButton(onClick = { onManage(group) }, modifier = Modifier.fillMaxWidth()) { Text("Gestisci gruppo") }
            }
            OutlinedButton(onClick = { onLeave(group) }, modifier = Modifier.fillMaxWidth()) { Text("Lascia gruppo") }
        }
    }
}

@Composable
fun ProfileScreen(
    state: RanklyUiState,
    nickname: String,
    onNicknameChange: (String) -> Unit,
    onSaveNickname: () -> Unit,
    onAvatarChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onJoinOrCreateGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val average = state.personalRatings
        .map { it.rating.totalScore }
        .let { if (it.isEmpty()) 0.0 else it.average() }
    val adminGroups = state.groups.count { it.createdByDeviceId == state.deviceId }
    val evaluatorGroups = state.groups.size - adminGroups
    val context = LocalContext.current
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            onAvatarChange(it.toString())
        }
    }
    Column(
        modifier = modifier.fillMaxSize().background(Color(0xFF0D1326)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Profilo", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        LocalImage(uri = state.avatarUri, modifier = Modifier.size(72.dp))
        OutlinedTextField(
            value = nickname,
            onValueChange = { onNicknameChange(it.take(50)) },
            label = { Text("Nickname locale") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = onSaveNickname, modifier = Modifier.fillMaxWidth()) { Text("Salva nickname") }
        OutlinedButton(onClick = { avatarPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.avatarUri.isBlank()) "Carica avatar" else "Cambia avatar")
        }
        Card(modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF1A2440))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Device ID: ${state.deviceId.take(8)}…", color = Color(0xFFB8C1DD))
                Text("Gruppi totali: ${state.groups.size}", color = Color.White)
                Text("ADMIN: $adminGroups  ·  VALUTATORE: $evaluatorGroups", color = Color(0xFF9DA8C5))
                Text("Valutazioni: ${state.personalRatings.size}", color = Color.White)
                Text("Media voti: ${"%.1f".format(average)} / 11", color = Color(0xFFCBFF3D), fontWeight = FontWeight.Bold)
            }
        }
        OutlinedButton(onClick = onJoinOrCreateGroup, modifier = Modifier.fillMaxWidth()) { Text("Crea o unisciti a un gruppo") }
        OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Aggiorna") }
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
