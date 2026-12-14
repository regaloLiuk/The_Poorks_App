package com.rankly.app.ui.auth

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rankly.app.domain.AccountRules
import com.rankly.app.ui.components.BannerTone
import com.rankly.app.ui.components.BentoCard
import com.rankly.app.ui.components.BottomActionBar
import com.rankly.app.ui.components.BrandLogo
import com.rankly.app.ui.components.ChoicePill
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.InlineBanner
import com.rankly.app.ui.components.PasswordField
import com.rankly.app.ui.components.PoorksTextField
import com.rankly.app.ui.components.SectionTitle
import com.rankly.app.ui.components.ToggleRow
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import com.rankly.app.ui.theme.PoorksTheme

private const val MAX_RECOVERY_CODE_LENGTH = 48

/**
 * Accesso con nickname e password oppure creazione dell'account (lo stesso su app Android e PWA).
 *
 * - Se sul dispositivo ci sono gruppi e voti della versione senza account ([hasLegacyProfile]),
 *   la registrazione li conserva: per questo la scheda "Crea account" è quella iniziale.
 * - Il codice di recupero facoltativo importa un profilo salvato con la versione precedente.
 *
 * Stati: il caricamento è mostrato dal pulsante principale ([isSubmitting]); gli errori di
 * validazione compaiono sotto al form, quelli del server tramite snackbar.
 */
@Composable
fun AuthScreen(
    hasLegacyProfile: Boolean,
    legacyNickname: String,
    isSubmitting: Boolean,
    onLogin: (nickname: String, password: String) -> Unit,
    onRegister: (nickname: String, password: String, confirmation: String, recoveryCode: String) -> Unit
) {
    var registerMode by rememberSaveable { mutableStateOf(hasLegacyProfile) }
    var nickname by rememberSaveable {
        mutableStateOf(if (hasLegacyProfile) AccountRules.sanitizeNickname(legacyNickname) else "")
    }
    // Password e codice di recupero restano solo in memoria: non vengono salvati nello stato dell'Activity.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var recoveryCode by remember { mutableStateOf("") }
    var useRecoveryCode by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    fun submit() {
        validationError = when {
            registerMode -> AccountRules.validateNickname(nickname)
                ?: AccountRules.validatePassword(password, confirmation)
            nickname.isBlank() || password.isEmpty() -> "Inserisci nickname e password."
            else -> null
        }
        if (validationError != null) return
        if (registerMode) {
            onRegister(nickname, password, confirmation, if (useRecoveryCode) recoveryCode else "")
        } else {
            onLogin(nickname, password)
        }
    }

    fun switchMode(register: Boolean) {
        registerMode = register
        validationError = null
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = PoorksColors.TextPrimary,
        topBar = { Spacer(Modifier.statusBarsPadding()) },
        bottomBar = {
            BottomActionBar {
                GradientButton(
                    text = if (registerMode) "Crea account" else "Accedi",
                    loading = isSubmitting,
                    modifier = Modifier.weight(1f),
                    onClick = { submit() }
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
            AuthHero()

            if (hasLegacyProfile) {
                InlineBanner(
                    message = "Su questo dispositivo ci sono gruppi e voti della versione precedente: " +
                        "crea il tuo account per conservarli.",
                    tone = BannerTone.Info
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ChoicePill(
                    text = "🔑 Accedi",
                    selected = !registerMode,
                    onClick = { switchMode(register = false) },
                    modifier = Modifier.weight(1f)
                )
                ChoicePill(
                    text = "✨ Crea account",
                    selected = registerMode,
                    onClick = { switchMode(register = true) },
                    modifier = Modifier.weight(1f)
                )
            }

            BentoCard(modifier = Modifier.fillMaxWidth()) {
                SectionTitle(text = if (registerMode) "Nuovo account" else "Accedi al tuo account")
                PoorksTextField(
                    value = nickname,
                    onValueChange = { nickname = AccountRules.sanitizeNickname(it) },
                    label = "Nickname",
                    placeholder = "Es. marco.rossi",
                    supportingText = if (registerMode) AccountRules.NICKNAME_HINT else null,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                PasswordField(
                    value = password,
                    onValueChange = { password = it.take(AccountRules.MAX_PASSWORD_LENGTH) },
                    label = "Password",
                    supportingText = if (registerMode) {
                        "Almeno ${AccountRules.MIN_PASSWORD_LENGTH} caratteri."
                    } else {
                        null
                    },
                    enabled = !isSubmitting,
                    imeAction = if (registerMode) ImeAction.Next else ImeAction.Done,
                    modifier = Modifier.fillMaxWidth()
                )
                if (registerMode) {
                    PasswordField(
                        value = confirmation,
                        onValueChange = { confirmation = it.take(AccountRules.MAX_PASSWORD_LENGTH) },
                        label = "Conferma password",
                        enabled = !isSubmitting,
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (registerMode) {
                ToggleRow(
                    title = "Ho un codice di recupero",
                    subtitle = "Importa gruppi e voti salvati con la versione precedente dell'app.",
                    leading = "🗝️",
                    checked = useRecoveryCode,
                    onCheckedChange = { useRecoveryCode = it },
                    enabled = !isSubmitting
                )
                if (useRecoveryCode) {
                    PoorksTextField(
                        value = recoveryCode,
                        onValueChange = { recoveryCode = it.take(MAX_RECOVERY_CODE_LENGTH) },
                        label = "Codice di recupero",
                        placeholder = "A1B2-C3D4-…",
                        enabled = !isSubmitting,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                HelperText(
                    "Il nickname è univoco e ti identifica in tutti i gruppi: potrai cambiarlo dal Profilo. " +
                        "Con nickname e password accedi anche dalla versione web per iPhone."
                )
            } else if (hasLegacyProfile) {
                HelperText(
                    text = "Accedendo a un account esistente, i gruppi e i voti di questo dispositivo " +
                        "non verranno trasferiti.",
                    color = PoorksColors.Sun
                )
            } else {
                HelperText("Non hai ancora un account? Scegli \"Crea account\": bastano un nickname e una password.")
            }

            validationError?.let { message ->
                Text(text = message, color = PoorksColors.Error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HelperText(text: String, color: Color = PoorksColors.TextSecondary) {
    Text(text = text, color = color, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun AuthHero() {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        brush = PoorksBrushes.Hero,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sunburst(centerFraction = Offset(0.5f, 0.32f), rays = 22, alpha = 0.18f)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BrandLogo(size = 96.dp)
                Text(
                    text = "The Poorks App",
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Accedi con il tuo nickname: gruppi, voti e ruoli ti seguono su ogni dispositivo.",
                    color = PoorksColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949, heightDp = 900)
@Composable
private fun AuthLoginPreview() {
    PoorksTheme {
        AuthScreen(
            hasLegacyProfile = false,
            legacyNickname = "",
            isSubmitting = false,
            onLogin = { _, _ -> },
            onRegister = { _, _, _, _ -> }
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF071949, heightDp = 1100)
@Composable
private fun AuthLegacyRegisterPreview() {
    PoorksTheme {
        AuthScreen(
            hasLegacyProfile = true,
            legacyNickname = "Luca Rossi",
            isSubmitting = false,
            onLogin = { _, _ -> },
            onRegister = { _, _, _, _ -> }
        )
    }
}
