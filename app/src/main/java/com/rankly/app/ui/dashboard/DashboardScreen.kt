package com.rankly.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.RankedSubject
import com.rankly.app.domain.model.ScoringConfig
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.ui.GroupBoard
import com.rankly.app.ui.PreviewData
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.ChipFlow
import com.rankly.app.ui.components.ChoicePill
import com.rankly.app.ui.components.CircleIconButton
import com.rankly.app.ui.components.EmptyState
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.GroupLogo
import com.rankly.app.ui.components.MembersStrip
import com.rankly.app.ui.components.RankBadge
import com.rankly.app.ui.components.RoleBadge
import com.rankly.app.ui.components.ScoreBox
import com.rankly.app.ui.components.SearchField
import com.rankly.app.ui.components.StatChip
import com.rankly.app.ui.components.TypeChip
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

/** Filtri per tipologia della classifica. */
enum class SubjectFilter(val label: String) {
    ALL("Tutti"),
    FICTIONAL("🎬 Fantasia"),
    REAL("👤 Reali")
}

/**
 * Dashboard: classifica generale del gruppo selezionato con intestazione, selettore gruppi,
 * Stories Bar dei membri, statistiche Bento, ricerca/filtri, podio (#1–#3) e lista completa.
 */
@Composable
fun DashboardScreen(
    board: GroupBoard,
    groups: List<FriendGroup>,
    selectedGroupCode: String?,
    deviceId: String,
    myNickname: String,
    myAvatar: String,
    isRefreshing: Boolean,
    contentPadding: PaddingValues,
    onSelectGroup: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenSubject: (String) -> Unit,
    onCreateSubject: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    banner: (@Composable () -> Unit)? = null
) {
    val group = board.group
    val config = group.scoring
    val isAdmin = group.isAdmin(deviceId)
    var query by rememberSaveable(board.groupId) { mutableStateOf("") }
    var filterName by rememberSaveable(board.groupId) { mutableStateOf(SubjectFilter.ALL.name) }
    val filter = SubjectFilter.valueOf(filterName)
    val filtering = query.isNotBlank() || filter != SubjectFilter.ALL
    val voted = board.entries.filter { it.position != null }
    val showPodium = !filtering && voted.isNotEmpty()
    val podium = if (showPodium) voted.take(3) else emptyList()
    val listEntries = if (showPodium) {
        board.entries.drop(podium.size)
    } else {
        board.entries.filter { it.matches(query, filter) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            DashboardHeader(
                group = group,
                isAdmin = isAdmin,
                memberCount = board.members.size,
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        if (banner != null) {
            item(key = "banner") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) { banner() }
            }
        }
        if (groups.size > 1) {
            item(key = "switcher") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups, key = { it.inviteCode }) { candidate ->
                        ChoicePill(
                            text = candidate.name,
                            selected = candidate.inviteCode == (selectedGroupCode ?: group.inviteCode),
                            onClick = { onSelectGroup(candidate.inviteCode) }
                        )
                    }
                }
            }
        }
        item(key = "stories") {
            MembersStrip(
                members = board.members,
                myDeviceId = deviceId,
                myName = myNickname,
                myAvatar = myAvatar,
                onMyProfileClick = onOpenProfile
            )
        }
        item(key = "stats") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(label = "Soggetti", value = board.entries.size.toString(), modifier = Modifier.weight(1f))
                StatTile(label = "Voti", value = board.totalVotes.toString(), modifier = Modifier.weight(1f))
                StatTile(
                    label = "Da votare",
                    value = board.pending.size.toString(),
                    highlight = board.pending.isNotEmpty(),
                    onClick = onOpenPending,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "search") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SearchField(
                    value = query,
                    onValueChange = { query = it.take(80) },
                    placeholder = "Cerca soggetto o contesto…"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectFilter.entries.forEach { option ->
                        ChoicePill(
                            text = option.label,
                            selected = option == filter,
                            onClick = { filterName = option.name }
                        )
                    }
                }
            }
        }
        if (showPodium) {
            item(key = "podium") {
                Podium(
                    entries = podium,
                    config = config,
                    onOpen = onOpenSubject,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        when {
            board.entries.isEmpty() -> item(key = "empty") {
                if (isAdmin) {
                    EmptyState(
                        emoji = "✨",
                        title = "Nessun soggetto ancora",
                        message = "Proponi il primo soggetto: tutto il gruppo potrà votarlo.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                        action = {
                            GradientButton(text = "Proponi un soggetto", onClick = onCreateSubject, icon = Icons.Filled.Add)
                        }
                    )
                } else {
                    EmptyState(
                        emoji = "⏳",
                        title = "In attesa di proposte",
                        message = "L'Amministratore non ha ancora proposto soggetti da votare.",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            listEntries.isEmpty() && filtering -> item(key = "no-results") {
                EmptyState(
                    emoji = "🔍",
                    title = "Nessun risultato",
                    message = "Nessun soggetto corrisponde alla ricerca o ai filtri.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        items(listEntries, key = { it.subject.id ?: it.subject.name }) { entry ->
            RankRow(
                entry = entry,
                config = config,
                onClick = { entry.subject.id?.let(onOpenSubject) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun DashboardHeader(
    group: FriendGroup,
    isAdmin: Boolean,
    memberCount: Int,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GroupLogo(logo = group.logoUri, name = group.name, size = 58.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = group.name.uppercase(),
                color = PoorksColors.TextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoleBadge(isAdmin = isAdmin)
                Text(
                    text = if (memberCount == 1) "1 membro" else "$memberCount membri",
                    color = PoorksColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        if (isRefreshing) {
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = PoorksColors.Pink,
                    strokeWidth = 2.5.dp
                )
            }
        } else {
            CircleIconButton(icon = Icons.Filled.Refresh, contentDescription = "Aggiorna classifica", onClick = onRefresh)
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    BentoCard(
        modifier = modifier,
        onClick = onClick,
        brush = if (highlight) PoorksBrushes.Primary else null,
        borderColor = if (highlight) Color.Transparent else PoorksColors.Outline.copy(alpha = 0.55f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = if (highlight) PoorksColors.OnAccent else PoorksColors.TextPrimary,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Text(
            text = label,
            color = if (highlight) PoorksColors.OnAccent.copy(alpha = 0.8f) else PoorksColors.TextMuted,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

/** Podio visivo: #2 a sinistra, #1 al centro (più alto, bordo oro), #3 a destra. */
@Composable
private fun Podium(
    entries: List<RankedSubject>,
    config: ScoringConfig,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        PodiumTile(entry = entries.getOrNull(1), position = 2, height = 160.dp, config = config, onOpen = onOpen, modifier = Modifier.weight(1f))
        PodiumTile(entry = entries.getOrNull(0), position = 1, height = 196.dp, config = config, onOpen = onOpen, modifier = Modifier.weight(1.15f))
        PodiumTile(entry = entries.getOrNull(2), position = 3, height = 140.dp, config = config, onOpen = onOpen, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PodiumTile(
    entry: RankedSubject?,
    position: Int,
    height: Dp,
    config: ScoringConfig,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val medal = when (position) {
        1 -> PoorksColors.Gold
        2 -> PoorksColors.Silver
        else -> PoorksColors.Bronze
    }
    if (entry == null) {
        Box(
            modifier = modifier
                .height(height)
                .clip(MaterialTheme.shapes.large)
                .background(PoorksColors.NavyRaised.copy(alpha = 0.6f))
                .border(1.dp, PoorksColors.OutlineSoft, MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "#$position", color = PoorksColors.TextMuted, style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    val subjectId = entry.subject.id
    val starred = entry.stats.bonusRates.any { it >= 0.5 }
    BentoCard(
        modifier = modifier.height(height),
        onClick = subjectId?.let { id -> { onOpen(id) } },
        brush = if (position == 1) PoorksBrushes.Hero else null,
        borderBrush = if (position == 1) PoorksBrushes.Sunburst else null,
        borderColor = medal.copy(alpha = 0.55f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        RankBadge(position = position, size = 34.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.subject.name,
                color = PoorksColors.TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.subject.subjectType == SubjectType.REAL) "👤 Reale" else "🎬 Fantasia",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = ScoreFormat.score(entry.stats.averageTotal) + if (starred) "★" else "",
                color = medal,
                style = if (position == 1) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text(
                text = "/${ScoreFormat.number(config.maxTotal)}",
                color = PoorksColors.TextMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
            )
        }
    }
}

/** Riga di classifica: posizione, nome, tipologia, punteggio e sotto-statistiche (C1, C2, bonus, voti). */
@Composable
private fun RankRow(
    entry: RankedSubject,
    config: ScoringConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stats = entry.stats
    val subject = entry.subject
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RankBadge(position = entry.position)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = subject.name,
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TypeChip(type = subject.subjectType)
                    if (!subject.subtitle.isNullOrBlank()) {
                        Text(
                            text = subject.subtitle,
                            color = PoorksColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            ScoreBox(
                total = if (stats.hasVotes) stats.averageTotal else null,
                maxTotal = config.maxTotal,
                starred = stats.bonusRates.any { it >= 0.5 }
            )
        }
        if (stats.hasVotes) {
            ChipFlow {
                config.categories.forEachIndexed { index, label ->
                    StatChip(label = label, value = ScoreFormat.score(stats.categoryAverages.getOrElse(index) { 0.0 }))
                }
                config.bonuses.forEachIndexed { index, bonus ->
                    StatChip(
                        label = "✨ ${bonus.name}",
                        value = ScoreFormat.percent(stats.bonusRates.getOrElse(index) { 0.0 }),
                        valueColor = PoorksColors.Sun
                    )
                }
                StatChip(label = "Voti", value = stats.votes.toString())
            }
        } else {
            Text(text = "Ancora nessun voto", color = PoorksColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun RankedSubject.matches(query: String, filter: SubjectFilter): Boolean {
    val text = query.trim()
    val matchesText = text.isEmpty() ||
        subject.name.contains(text, ignoreCase = true) ||
        subject.subtitle.orEmpty().contains(text, ignoreCase = true)
    val matchesType = when (filter) {
        SubjectFilter.ALL -> true
        SubjectFilter.FICTIONAL -> subject.subjectType == SubjectType.FICTIONAL
        SubjectFilter.REAL -> subject.subjectType == SubjectType.REAL
    }
    return matchesText && matchesType
}

@Preview(showBackground = true, backgroundColor = 0xFF071949, heightDp = 1400)
@Composable
private fun DashboardPreview() {
    PoorksTheme {
        DashboardScreen(
            board = PreviewData.board,
            groups = listOf(PreviewData.group, PreviewData.group.copy(id = "g2", inviteCode = "POORK-ABC234", name = "Anime Club")),
            selectedGroupCode = PreviewData.group.inviteCode,
            deviceId = PreviewData.ME,
            myNickname = "Luca",
            myAvatar = "",
            isRefreshing = false,
            contentPadding = PaddingValues(0.dp),
            onSelectGroup = {},
            onRefresh = {},
            onOpenSubject = {},
            onCreateSubject = {},
            onOpenPending = {},
            onOpenProfile = {}
        )
    }
}
