package com.rankly.app.ui.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rankly.app.data.local.ImageCodec
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.model.GroupDraft
import com.rankly.app.ui.GroupBoard
import com.rankly.app.ui.components.BannerTone
import com.rankly.app.ui.components.BottomActionBar
import com.rankly.app.ui.components.GradientButton
import com.rankly.app.ui.components.InlineBanner
import com.rankly.app.ui.components.PoorksScaffold
import com.rankly.app.ui.components.rememberImagePicker
import com.rankly.app.ui.theme.PoorksColors

/**
 * Gestione del gruppo, accessibile solo all'Amministratore: nome, logo, categorie, scala,
 * bonus e commenti. Dopo il primo voto la struttura di voto è bloccata (solo rinomina).
 */
@Composable
fun GroupSettingsScreen(
    board: GroupBoard,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSave: (GroupDraft) -> Unit,
    onMessage: (String) -> Unit
) {
    val editor = rememberSaveable(board.groupId, saver = GroupEditorState.Saver) {
        GroupEditorState.from(board.group)
    }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val pickLogo = rememberImagePicker(
        sizePx = ImageCodec.LOGO_SIZE_PX,
        onImage = { editor.logo = it },
        onError = onMessage
    )

    PoorksScaffold(
        title = "Gestisci gruppo",
        subtitle = board.group.name,
        onBack = onBack,
        bottomBar = {
            BottomActionBar {
                GradientButton(
                    text = "Salva impostazioni",
                    loading = isSubmitting,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val draft = editor.toDraft()
                        val error = GroupRules.validate(draft)
                            ?: GroupRules.LOCKED_STRUCTURE_MESSAGE.takeIf {
                                board.isStructureLocked && GroupRules.isStructureChanged(board.group, draft)
                            }
                        validationError = error
                        if (error == null) onSave(draft)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (board.isStructureLocked) {
                InlineBanner(message = GroupRules.LOCKED_STRUCTURE_MESSAGE, tone = BannerTone.Warning)
            }
            GroupConfigEditor(
                state = editor,
                structureLocked = board.isStructureLocked,
                onPickLogo = pickLogo
            )
            validationError?.let { message ->
                Text(
                    text = message,
                    color = PoorksColors.Error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
