package com.rankly.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.model.GroupDraft
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.BottomActionBar
import com.rankly.app.ui.components.BrandLogo
import com.rankly.app.ui.components.ChoicePill
import com.rankly.app.ui.components.GhostButton
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.PoorksAvatar
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.ScreenTopBar
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.ToggleRow
import com.rankly.app.ui.components.rememberImagePicker
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.group.GroupConfigEditor
import com.rankly.app.ui.group.GroupEditorState
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

/**
 * Account senza gruppi (e "Crea o unisciti" dai menu): scelta tra creare un gruppo
 * (diventando Amministratore) oppure entrare con codice invito (come Valutatore, anche anonimo).
 * Il nickname è quello univoco dell'account (modificabile dal Profilo); qui si può cambiare l'avatar.
 */
@Composable
fun GroupSetupScreen(
    nickname: String,
    avatar: String,
    isSubmitting: Boolean,
    onBack: (() -> Unit)?,
    onAvatarPicked: (String) -> Unit,
    onCreate: (draft: GroupDraft) -> Unit,
    onJoin: (code: String, anonymous: Boolean) -> Unit,
    onMessage: (String) -> Unit,
    onLogout: (() -> Unit)? = null
) {
    var createMode by rememberSaveable { mutableStateOf(true) }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var anonymousJoin by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val editor = rememberSaveable(saver = GroupEditorState.Saver) { GroupEditorState.from(null) }
    val pickAvatar = rememberImagePicker(sizePx = ImageCodec.AVATAR_SIZE_PX, onImage = onAvatarPicked, onError = onMessage)
    val pickLogo = rememberImagePicker(
        sizePx = ImageCodec.LOGO_SIZE_PX,
        onImage = { editor.logo = it },
        onError = onMessage
    )

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = PoorksColors.TextPrimary,
        topBar = {
            if (onBack != null) {
                ScreenTopBar(title = "Nuovo gruppo", onBack = onBack)
            } else {
                Spacer(Modifier.statusBarsPadding())
            }
        },
        bottomBar = {
            BottomActionBar {
                GradientButton(
                    text = if (createMode) "Crea gruppo" else "Unisciti al gruppo",
                    loading = isSubmitting,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (createMode) {
                            val draft = editor.toDraft()
                            validationError = GroupRules.validate(draft)
                            if (validationError == null) onCreate(draft)
                        } else {
                            validationError = if (inviteCode.isBlank()) "Inserisci il codice invito." else null
                            if (validationError == null) onJoin(inviteCode, anonymousJoin)
                        }
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (onBack == null) WelcomeHero()

            BentoCard(modifier = Modifier.fillMaxWidth()) {
                SectionTitle(text = "Il tuo profilo")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PoorksAvatar(
                        image = avatar,
                        name = nickname.ifBlank { "Tu" },
                        size = 68.dp,
                        ring = PoorksBrushes.Primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = nickname,
                            color = PoorksColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (!createMode && anonymousJoin) {
                                "In forma anonima nickname e avatar non saranno mostrati."
                            } else {
                                "Nickname e avatar visibili ai membri del gruppo"
                            },
                            color = PoorksColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        GhostButton(
                            text = if (avatar.isBlank()) "Carica avatar" else "Cambia avatar",
                            onClick = pickAvatar,
                            enabled = !isSubmitting,
                            icon = Icons.Filled.Edit
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ChoicePill(
                    text = "✨ Crea un gruppo",
                    selected = createMode,
                    onClick = {
                        createMode = true
                        validationError = null
                    },
                    modifier = Modifier.weight(1f)
                )
                ChoicePill(
                    text = "🔑 Unisciti",
                    selected = !createMode,
                    onClick = {
                        createMode = false
                        validationError = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (createMode) {
                Text(
                    text = "Diventerai l'Amministratore: deciderai categorie, scala, bonus e soggetti da votare.",
                    color = PoorksColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                GroupConfigEditor(state = editor, structureLocked = false, onPickLogo = pickLogo)
            } else {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    SectionTitle(text = "Codice invito")
                    PoorksTextField(
                        value = inviteCode,
                        onValueChange = { value ->
                            inviteCode = value.uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(12)
                        },
                        label = null,
                        placeholder = "POORK-XXXXXX",
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Chiedi il codice all'Amministratore del gruppo.",
                        color = PoorksColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                ToggleRow(
                    title = "Entra come votante anonimo",
                    subtitle = "Nickname e avatar non saranno mostrati e i tuoi voti saranno anonimi di default.",
                    leading = "🕵️",
                    checked = anonymousJoin,
                    onCheckedChange = { anonymousJoin = it }
                )
            }

            validationError?.let { message ->
                Text(text = message, color = PoorksColors.Error, style = MaterialTheme.typography.bodyMedium)
            }

            if (onLogout != null) {
                GhostButton(
                    text = "Esci dall'account",
                    onClick = onLogout,
                    enabled = !isSubmitting,
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    color = PoorksColors.Error,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun WelcomeHero() {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        brush = PoorksBrushes.Hero,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sunburst(centerFraction = Offset(0.5f, 0.32f), rays = 22, alpha = 0.18f)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BrandLogo(size = 112.dp)
                Text(
                    text = "The Poorks App",
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Votate, commentate e scoprite chi conquista la lode.",
                    color = PoorksColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949)
@Composable
private fun GroupSetupPreview() {
    PoorksTheme {
        GroupSetupScreen(
            nickname = "luca.rossi",
            avatar = "",
            isSubmitting = false,
            onBack = null,
            onAvatarPicked = {},
            onCreate = {},
            onJoin = { _, _ -> },
            onMessage = {},
            onLogout = {}
        )
    }
}
