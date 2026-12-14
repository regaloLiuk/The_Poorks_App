package com.rankly.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.BuildConfig
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.domain.AccountRules
import com.rankly.app.domain.ScoreFormat
import com.rankly.app.ui.PersonalVote
import com.rankly.app.ui.PreviewData
import com.rankly.app.ui.RanklyUiState
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.CircleIconButton
import com.rankly.app.ui.components.EmptyState
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.PasswordField
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.PoorksIcons
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.TagPill
import com.rankly.app.ui.components.TypeChip
import com.rankly.app.ui.components.rememberImagePicker
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

/**
 * Profilo dell'account: avatar, nickname univoco (salvato su Supabase e aggiornato in tutti i
 * gruppi), statistiche personali, "I miei voti" (inclusi quelli anonimi, con badge "Voto Anonimo")
 * e gestione dell'account (cambio password e uscita).
 */
@Composable
fun ProfileScreen(
    state: RanklyUiState,
    contentPadding: PaddingValues,
    onSaveNickname: (String) -> Unit,
    onAvatarPicked: (String) -> Unit,
    onOpenVote: (String) -> Unit,
    onAddGroup: () -> Unit,
    onRefresh: () -> Unit,
    onMessage: (String) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, confirmation: String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nickname by rememberSaveable(state.nickname) { mutableStateOf(state.nickname) }
    val clipboard = LocalClipboardManager.current
    val pickAvatar = rememberImagePicker(sizePx = ImageCodec.AVATAR_SIZE_PX, onImage = onAvatarPicked, onError = onMessage)
    val adminGroups = state.groups.count { it.isAdmin(state.deviceId) }
    val votes = state.personalVotes
    val anonymousVotes = votes.count { it.rating.isAnonymous }
    // Media normalizzata in decimi: confrontabile anche tra gruppi con scale diverse.
    val averageTenths = votes
        .filter { it.maxTotal > 0.0 }
        .map { it.total / it.maxTotal * 10.0 }
        .takeIf { it.isNotEmpty() }
        ?.average()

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
            Text(text = "Profilo", color = PoorksColors.TextPrimary, style = MaterialTheme.typography.headlineLarge)
        }
        item(key = "identity") {
            BentoCard(modifier = Modifier.fillMaxWidth(), brush = PoorksBrushes.Hero, contentPadding = PaddingValues(0.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sunburst(centerFraction = Offset(0.5f, 0.2f), rays = 20, alpha = 0.12f)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        PoorksAvatar(
                            image = state.avatar,
                            name = state.nickname.ifBlank { "Tu" },
                            size = 104.dp,
                            ring = PoorksBrushes.Primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClickLabel = "Cambia avatar", onClick = pickAvatar)
                        )
                        CircleIconButton(
                            icon = Icons.Filled.Edit,
                            contentDescription = "Cambia avatar",
                            onClick = pickAvatar,
                            container = PoorksColors.Pink,
                            tint = PoorksColors.OnAccent,
                            modifier = Modifier.offset(x = 4.dp, y = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PoorksTextField(
                            value = nickname,
                            onValueChange = { nickname = AccountRules.sanitizeNickname(it) },
                            label = "Nickname",
                            supportingText = "Univoco: ti identifica in tutti i gruppi",
                            modifier = Modifier.weight(1f)
                        )
                        CircleIconButton(
                            icon = Icons.Filled.Check,
                            contentDescription = "Salva nickname",
                            onClick = {
                                val error = AccountRules.validateNickname(nickname)
                                if (error != null) onMessage(error) else onSaveNickname(nickname)
                            },
                            enabled = !state.isSubmitting && nickname.trim() != state.nickname,
                            container = PoorksColors.Pink,
                            tint = PoorksColors.OnAccent
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ID account: ${state.deviceId.take(8)}…",
                            color = PoorksColors.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall
                        )
                        CircleIconButton(
                            icon = PoorksIcons.Copy,
                            contentDescription = "Copia ID account",
                            onClick = {
                                clipboard.setText(AnnotatedString(state.deviceId))
                                onMessage("ID account copiato.")
                            }
                        )
                    }
                }
            }
        }
        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileStat(
                        value = state.groups.size.toString(),
                        label = "Gruppi · $adminGroups admin, ${state.groups.size - adminGroups} valutatore",
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStat(value = votes.size.toString(), label = "Voti espressi", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileStat(
                        value = averageTenths?.let { ScoreFormat.score(it) } ?: "–",
                        label = "Media voti (in decimi)",
                        accent = true,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStat(value = anonymousVotes.toString(), label = "Voti anonimi", modifier = Modifier.weight(1f))
                }
            }
        }
        item(key = "account") {
            AccountCard(
                nickname = state.nickname,
                isSubmitting = state.isSubmitting,
                onChangePassword = onChangePassword,
                onLogout = onLogout
            )
        }
        item(key = "votes-title") {
            SectionTitle(text = "I miei voti")
        }
        if (votes.isEmpty()) {
            item(key = "votes-empty") {
                EmptyState(
                    emoji = "⭐",
                    title = "Ancora nessun voto",
                    message = "I tuoi voti compariranno qui, ordinati dal migliore."
                )
            }
        }
        items(votes, key = { it.rating.id ?: "${it.subject.id}-${it.rating.deviceId}" }) { vote ->
            PersonalVoteRow(
                vote = vote,
                onClick = if (vote.isInJoinedGroup) {
                    vote.subject.id?.let { id -> { onOpenVote(id) } }
                } else {
                    null
                }
            )
        }
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(
                    text = "Crea o unisciti a un gruppo",
                    onClick = onAddGroup,
                    icon = Icons.Filled.Add,
                    modifier = Modifier.fillMaxWidth()
                )
                GhostButton(
                    text = "Aggiorna dati",
                    onClick = onRefresh,
                    icon = Icons.Filled.Refresh,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "The Poorks App · versione ${BuildConfig.VERSION_NAME}",
                    color = PoorksColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

/**
 * Gestione dell'account: lo stesso nickname e la stessa password valgono per app Android e PWA.
 * Il cambio password scollega gli altri dispositivi; l'uscita rimuove i dati da questo dispositivo.
 */
@Composable
private fun AccountCard(
    nickname: String,
    isSubmitting: Boolean,
    onChangePassword: (currentPassword: String, newPassword: String, confirmation: String) -> Unit,
    onLogout: () -> Unit
) {
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }

    BentoCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(text = "Account")
        Text(
            text = "Accedi come $nickname con la tua password dall'app Android o dalla versione web: " +
                "gruppi, voti e ruoli ti seguono su ogni dispositivo.",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        GhostButton(
            text = "Cambia password",
            onClick = { showPasswordDialog = true },
            enabled = !isSubmitting,
            icon = Icons.Filled.Lock,
            modifier = Modifier.fillMaxWidth()
        )
        GhostButton(
            text = "Esci dall'account",
            onClick = { confirmLogout = true },
            enabled = !isSubmitting,
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            color = PoorksColors.Error,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onConfirm = { current, newPassword, confirmation ->
                showPasswordDialog = false
                onChangePassword(current, newPassword, confirmation)
            }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) { Text("Esci", color = PoorksColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Annulla", color = PoorksColors.TextSecondary) }
            },
            title = { Text("Uscire dall'account?") },
            text = {
                Text("Gruppi e voti restano salvati sull'account: per ritrovarli ti serviranno nickname e password.")
            },
            containerColor = PoorksColors.Card,
            titleContentColor = PoorksColors.TextPrimary,
            textContentColor = PoorksColors.TextSecondary
        )
    }
}

/** Dialog di cambio password con validazione locale; la password attuale è verificata dal database. */
@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (currentPassword: String, newPassword: String, confirmation: String) -> Unit
) {
    // Le password restano solo in memoria (niente rememberSaveable).
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambia password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PasswordField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it.take(AccountRules.MAX_PASSWORD_LENGTH) },
                    label = "Password attuale"
                )
                PasswordField(
                    value = newPassword,
                    onValueChange = { newPassword = it.take(AccountRules.MAX_PASSWORD_LENGTH) },
                    label = "Nuova password",
                    supportingText = "Almeno ${AccountRules.MIN_PASSWORD_LENGTH} caratteri."
                )
                PasswordField(
                    value = confirmation,
                    onValueChange = { confirmation = it.take(AccountRules.MAX_PASSWORD_LENGTH) },
                    label = "Conferma nuova password",
                    imeAction = ImeAction.Done
                )
                error?.let { message ->
                    Text(text = message, color = PoorksColors.Error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = if (currentPassword.isEmpty()) {
                    "Inserisci la password attuale."
                } else {
                    AccountRules.validatePassword(newPassword, confirmation)
                }
                if (error == null) onConfirm(currentPassword, newPassword, confirmation)
            }) { Text("Aggiorna", color = PoorksColors.Pink) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla", color = PoorksColors.TextSecondary) }
        },
        containerColor = PoorksColors.Card,
        titleContentColor = PoorksColors.TextPrimary,
        textContentColor = PoorksColors.TextSecondary
    )
}

@Composable
private fun ProfileStat(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    BentoCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = if (accent) PoorksColors.Sun else PoorksColors.TextPrimary,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Text(
            text = label,
            color = PoorksColors.TextMuted,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PersonalVoteRow(vote: PersonalVote, onClick: (() -> Unit)?) {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = vote.subject.name,
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (vote.isInJoinedGroup) vote.groupName else "${vote.groupName} · gruppo lasciato",
                    color = PoorksColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = ScoreFormat.score(vote.total),
                    color = PoorksColors.Pink,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "/${ScoreFormat.number(vote.maxTotal)}",
                    color = PoorksColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TypeChip(type = vote.subject.subjectType)
            if (vote.rating.isAnonymous) TagPill(text = "VOTO ANONIMO", color = PoorksColors.TextSecondary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949, heightDp = 1200)
@Composable
private fun ProfilePreview() {
    PoorksTheme {
        ProfileScreen(
            state = PreviewData.uiState,
            contentPadding = PaddingValues(0.dp),
            onSaveNickname = {},
            onAvatarPicked = {},
            onOpenVote = {},
            onAddGroup = {},
            onRefresh = {},
            onMessage = {},
            onChangePassword = { _, _, _ -> },
            onLogout = {}
        )
    }
}
