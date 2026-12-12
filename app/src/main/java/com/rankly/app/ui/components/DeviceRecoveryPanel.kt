package com.rankly.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.rankly.app.ui.theme.PoorksColors

@Composable
fun DeviceRecoveryPanel(
    isSubmitting: Boolean,
    onCreateCode: () -> Unit,
    onRestore: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRestoreDialog by rememberSaveable { mutableStateOf(false) }
    var recoveryCode by rememberSaveable { mutableStateOf("") }

    BentoCard(modifier = modifier.fillMaxWidth()) {
        SectionTitle(text = "Recupero dispositivo")
        Text(
            text = "Il codice permette di recuperare gruppi e voti dopo una reinstallazione. " +
                "Conservalo fuori dall'app: chi lo possiede può recuperare questa identità.",
            color = PoorksColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        GhostButton(
            text = "Genera o rinnova codice",
            onClick = onCreateCode,
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
        GhostButton(
            text = "Ho un codice di recupero",
            onClick = { showRestoreDialog = true },
            enabled = !isSubmitting,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreDialog = false
                recoveryCode = ""
            },
            title = { Text("Ripristina dispositivo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Inserisci il codice salvato in precedenza. Il codice verrà invalidato " +
                            "e ne verrà mostrato uno nuovo al termine del ripristino.",
                        color = PoorksColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    PoorksTextField(
                        value = recoveryCode,
                        onValueChange = { recoveryCode = it.take(48) },
                        label = "Codice di recupero",
                        placeholder = "A1B2-C3D4-…",
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = recoveryCode.isNotBlank() && !isSubmitting,
                    onClick = {
                        showRestoreDialog = false
                        onRestore(recoveryCode)
                        recoveryCode = ""
                    }
                ) {
                    Text("Ripristina", color = PoorksColors.Pink)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = {
                        showRestoreDialog = false
                        recoveryCode = ""
                    }
                ) {
                    Text("Annulla", color = PoorksColors.TextSecondary)
                }
            },
            containerColor = PoorksColors.Card
        )
    }
}

@Composable
fun DeviceRecoveryCodeDialog(
    code: String,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Salva il codice di recupero") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Questo codice viene mostrato una sola volta. Copialo e conservalo in un luogo " +
                        "sicuro, separato dal dispositivo. Generandone un altro, il precedente smette di funzionare.",
                    color = PoorksColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = code,
                    color = PoorksColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(code))
                    onMessage("Codice di recupero copiato.")
                }
            ) {
                Text("Copia codice", color = PoorksColors.Pink)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Ho salvato", color = PoorksColors.TextSecondary)
            }
        },
        containerColor = PoorksColors.Card
    )
}
