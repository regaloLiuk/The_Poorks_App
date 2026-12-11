package com.rankly.app.ui.group

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.ui.GroupBoard
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.ChipFlow
import com.rankly.app.ui.components.CircleIconButton
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.GroupLogo
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.PoorksIcons
import com.rankly.app.ui.components.RoleBadge
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.ToggleRow
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors

/**
 * Schermata "Gruppo Voto": informazioni del gruppo, codice invito, regole di voto e membri.
 * L'Amministratore accede anche alla gestione; i Valutatori vedono tutto in sola lettura.
 */
@Composable
fun GroupInfoScreen(
    board: GroupBoard,
    deviceId: String,
    isSubmitting: Boolean,
    contentPadding: PaddingValues,
    onManage: () -> Unit,
    onLeave: () -> Unit,
    onAddGroup: () -> Unit,
    onToggleAnonymous: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val group = board.group
    val isAdmin = group.isAdmin(deviceId)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var confirmLeave by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Text(text = "Gruppo", color = PoorksColors.TextPrimary, style = MaterialTheme.typography.headlineLarge)
        }
        item(key = "hero") {
            GroupHeroCard(board = board, isAdmin = isAdmin)
        }
        item(key = "invite") {
            InviteCodeCard(
                code = group.inviteCode,
                onCopy = {
                    clipboard.setText(AnnotatedString(group.inviteCode))
                    onMessage("Codice invito copiato!")
                },
                onShare = {
                    val text = "Unisciti al gruppo \"${group.name}\" su The Poorks App con il codice ${group.inviteCode}"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, "Condividi il codice invito"))
                }
            )
        }
        item(key = "rules") {
            VotingRulesCard(group = group, locked = board.isStructureLocked)
        }
        item(key = "members") {
            MembersCard(members = board.members, deviceId = deviceId)
        }
        item(key = "participation") {
            ToggleRow(
                title = "Partecipa in forma anonima",
                subtitle = "Nickname e avatar non vengono mostrati agli altri membri.",
                leading = "🕵️",
                checked = board.myMembership?.isAnonymous == true,
                onCheckedChange = onToggleAnonymous,
                enabled = !isSubmitting
            )
        }
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isAdmin) {
                    GradientButton(
                        text = "Gestisci gruppo",
                        onClick = onManage,
                        icon = Icons.Filled.Settings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                GhostButton(
                    text = "Crea o unisciti a un altro gruppo",
                    onClick = onAddGroup,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.fillMaxWidth()
                )
                GhostButton(
                    text = "Lascia gruppo",
                    onClick = { confirmLeave = true },
                    enabled = !isSubmitting,
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    color = PoorksColors.Error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onLeave()
                }) { Text("Lascia", color = PoorksColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Annulla", color = PoorksColors.TextSecondary) }
            },
            title = { Text("Lasciare ${group.name}?") },
            text = {
                Text(
                    if (isAdmin) {
                        "Sei l'Amministratore: potrai rientrare con il codice ${group.inviteCode} mantenendo i tuoi permessi."
                    } else {
                        "Potrai rientrare in qualsiasi momento con il codice ${group.inviteCode}."
                    }
                )
            },
            containerColor = PoorksColors.Card,
            titleContentColor = PoorksColors.TextPrimary,
            textContentColor = PoorksColors.TextSecondary
        )
    }
}

@Composable
private fun GroupHeroCard(board: GroupBoard, isAdmin: Boolean) {
    val group = board.group
    BentoCard(modifier = Modifier.fillMaxWidth(), brush = PoorksBrushes.Hero, contentPadding = PaddingValues(0.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sunburst(centerFraction = Offset(1f, 0f), rays = 18, alpha = 0.12f)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GroupLogo(logo = group.logoUri, name = group.name, size = 84.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = group.name,
                        color = PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    RoleBadge(isAdmin = isAdmin)
                    Text(
                        text = "Amministratore: ${board.adminName}",
                        color = PoorksColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "${board.members.size} partecipanti · ${board.entries.size} soggetti · ${board.totalVotes} voti",
                        color = PoorksColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteCodeCard(code: String, onCopy: () -> Unit, onShare: () -> Unit) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(text = "Codice invito")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = code,
                color = PoorksColors.Sun,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(PoorksColors.NavyRaised)
                    .border(1.dp, PoorksColors.Sun.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
            CircleIconButton(icon = PoorksIcons.Copy, contentDescription = "Copia codice", onClick = onCopy)
            CircleIconButton(icon = Icons.Filled.Share, contentDescription = "Condividi codice", onClick = onShare)
        }
        Text(
            text = "Condividilo con gli amici: entreranno come Valutatori.",
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun VotingRulesCard(group: FriendGroup, locked: Boolean) {
    val config = group.scoring
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Regole di voto",
            trailing = if (locked) {
                { TagPill(text = "STRUTTURA BLOCCATA", icon = Icons.Filled.Lock, color = PoorksColors.Sun) }
            } else {
                null
            }
        )
        Text(
            text = "Categorie (il voto è la loro somma)",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge
        )
        ChipFlow {
            config.categories.forEach { category ->
                TagPill(text = category, color = PoorksColors.PinkLight)
            }
        }
        Text(
            text = "Scala 0–${ScoreFormat.number(config.scoreMax)} · passo ${ScoreFormat.number(config.scoreStep)}",
            color = PoorksColors.TextPrimary,
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "Bonus (si sommano dopo la somma)",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge
        )
        if (config.bonuses.isEmpty()) {
            Text(text = "Nessun bonus configurato", color = PoorksColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        } else {
            ChipFlow {
                config.bonuses.forEach { bonus ->
                    TagPill(text = "✨ ${bonus.name} ${ScoreFormat.signed(bonus.value)}", color = PoorksColors.Sun)
                }
            }
        }
        Text(
            text = "Totale massimo ${ScoreFormat.number(config.maxTotal)} · Commenti ${if (group.commentsEnabled) "attivi" else "disattivati"}",
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun MembersCard(members: List<GroupMember>, deviceId: String) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(
            text = "Partecipanti",
            trailing = { TagPill(text = members.size.toString(), color = PoorksColors.TextSecondary, icon = PoorksIcons.Group) }
        )
        members.forEach { member ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PoorksAvatar(
                    image = member.avatar,
                    name = member.displayName,
                    size = 42.dp,
                    anonymous = member.isAnonymous,
                    ring = if (member.isAdmin) PoorksBrushes.Sunburst else null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (member.deviceId == deviceId) "${member.displayName} (tu)" else member.displayName,
                        color = PoorksColors.TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            member.isAdmin -> "Amministratore"
                            member.isAnonymous -> "Partecipa in forma anonima"
                            else -> "Valutatore"
                        },
                        color = PoorksColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (member.isAdmin) RoleBadge(isAdmin = true)
            }
        }
    }
}
