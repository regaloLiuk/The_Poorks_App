package com.rankly.app.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.domain.model.Rating
import kotlinx.coroutines.launch

private data class FormTarget(
    val group: FriendGroup?,
    val mode: RatingFormMode,
    val existingRating: Rating? = null
)

@Composable
fun RanklyRootScreen(viewModel: RanklyViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var formTarget by remember { mutableStateOf<FormTarget?>(null) }
    var detailSubject by remember { mutableStateOf<SubjectInstance?>(null) }
    var awaitingFormResult by remember { mutableStateOf(false) }
    var groupDialog by rememberSaveable { mutableStateOf(false) }
    var nickname by rememberSaveable(state.nickname) { mutableStateOf(state.nickname) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var selectedGroupIndex by rememberSaveable { mutableStateOf(0) }
    var groupToManage by remember { mutableStateOf<FriendGroup?>(null) }

    BackHandler(enabled = formTarget != null || detailSubject != null) {
        formTarget = null
        detailSubject = null
        viewModel.closeDetail()
    }

    LaunchedEffect(detailSubject) {
        detailSubject?.let(viewModel::openDetail)
    }
    LaunchedEffect(state.isSubmitting, state.notice) {
        if (state.isSubmitting) {
            awaitingFormResult = true
        } else if (awaitingFormResult && state.notice != null) {
            formTarget = null
            awaitingFormResult = false
        }
    }

    val ranklyTheme = darkColorScheme(
        primary = Color(0xFFD8FF58),
        onPrimary = Color(0xFF171A24),
        secondary = Color(0xFF9B8AFB),
        background = Color(0xFF0D1326),
        onBackground = Color(0xFFF7F8FC),
        surface = Color(0xFF171F36),
        onSurface = Color(0xFFF7F8FC),
        surfaceVariant = Color(0xFF26324F),
        outline = Color(0xFF68749A),
        error = Color(0xFFFF8A80)
    )
    MaterialTheme(colorScheme = ranklyTheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                groupToManage != null -> GroupManagementScreen(
                    group = groupToManage!!,
                    isSubmitting = state.isSubmitting,
                    error = state.error,
                    onBack = { groupToManage = null },
                    onSave = { name, cat1, cat2, bonus, scale, logo, comments ->
                        viewModel.updateGroup(
                            groupToManage!!,
                            name,
                            cat1,
                            cat2,
                            bonus,
                            scale,
                            logo,
                            comments
                        )
                    }
                )
                formTarget != null -> RatingFormScreen(
                    mode = formTarget!!.mode,
                    existingRating = formTarget!!.existingRating,
                    group = formTarget!!.group,
                    isSubmitting = state.isSubmitting,
                    error = state.error,
                    onBack = {
                        awaitingFormResult = false
                        formTarget = null
                    },
                    onSubmit = { name, type, cat1Label, cat2Label, bonusLabel, cat1, cat2, bonus, anonymous, note ->
                        val target = formTarget!!
                        if (target.mode == RatingFormMode.Create) {
                            viewModel.submitNewSubject(
                                name, type, cat1Label, cat2Label, bonusLabel, target.group,
                                cat1, cat2, bonus, anonymous, note
                            )
                        } else {
                            val subject = (target.mode as RatingFormMode.Contribute).existingSubject
                            viewModel.submitContribution(subject, cat1, cat2, bonus, anonymous, note)
                        }
                    }
                )
                detailSubject != null -> SubjectDetailScreen(
                    detail = state.detail,
                    isLoading = state.isLoading,
                    error = state.error,
                    currentDeviceId = state.deviceId,
                    onBack = {
                        detailSubject = null
                        viewModel.closeDetail()
                    },
                    onRate = {
                        val selected = detailSubject
                        if (selected != null) {
                            val existingRating = state.personalRatings
                                .firstOrNull { it.subject.id == selected.id }
                                ?.rating
                            val ownerGroup = state.groups.firstOrNull { it.id == selected.groupId }
                            formTarget = FormTarget(ownerGroup, RatingFormMode.Contribute(selected), existingRating)
                        }
                    }
                )
                state.deviceId.isNotBlank() && !state.isLoading && state.groups.isEmpty() -> FirstLaunchScreen(
                    isSubmitting = state.isSubmitting,
                    error = state.error,
                    onCreate = { name, nickname, avatarUri, logoUri, cat1Label, cat2Label, bonusLabel, scaleMax, bonusEnabled, commentsEnabled ->
                        if (nickname.isNotBlank()) viewModel.saveNickname(nickname)
                        if (avatarUri.isNotBlank()) viewModel.saveAvatar(avatarUri)
                        viewModel.createGroup(
                            name = name,
                            cat1Label = cat1Label,
                            cat2Label = cat2Label,
                            bonusLabel = bonusLabel,
                            scaleMax = scaleMax,
                            logoUri = logoUri,
                            commentsEnabled = commentsEnabled
                        )
                    },
                    onJoin = { code, nickname, avatarUri, anonymous ->
                        if (!anonymous && nickname.isNotBlank()) viewModel.saveNickname(nickname)
                        if (avatarUri.isNotBlank()) viewModel.saveAvatar(avatarUri)
                        viewModel.joinGroup(code)
                    }
                )
                else -> Scaffold(
                    containerColor = Color(0xFF121A31),
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.height(72.dp),
                            containerColor = Color(0xFF171F36)
                        ) {
                            val navItems = listOf("Dashboard", "Da valutare", "", "Gruppo", "Profilo")
                            val pendingCount = state.pendingSubjects[state.groups.getOrNull(selectedGroupIndex)?.id].orEmpty().size
                            navItems.forEachIndexed { index, label ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = {
                                        if (index == 2) {
                                            val group = state.groups.getOrNull(selectedGroupIndex)
                                            val isAdmin = group?.createdByDeviceId == state.deviceId
                                            if (isAdmin) {
                                                formTarget = FormTarget(group, RatingFormMode.Create)
                                            } else {
                                                val pending = state.pendingSubjects[group?.id].orEmpty()
                                                val firstPending = pending.firstOrNull()
                                                if (firstPending != null) {
                                                    formTarget = FormTarget(group, RatingFormMode.Contribute(firstPending))
                                                } else {
                                                    selectedTab = 1
                                                }
                                            }
                                        } else {
                                            selectedTab = index
                                        }
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFF151A2D),
                                        selectedTextColor = Color(0xFFCBFF3D),
                                        indicatorColor = if (index == 2) Color(0xFFCBFF3D) else Color(0xFF2A3556),
                                        unselectedIconColor = Color(0xFF9DA8C5),
                                        unselectedTextColor = Color(0xFF9DA8C5)
                                    ),
                                    icon = {
                                        if (index == 2) {
                                            Box(
                                                modifier = Modifier.size(52.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "+",
                                                    style = androidx.compose.ui.text.TextStyle(
                                                        fontSize = 26.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                )
                                            }
                                        } else {
                                            if (index == 1 && pendingCount > 0) {
                                                BadgedBox(
                                                    badge = { Badge(containerColor = Color(0xFFEED36C)) { Text(pendingCount.toString()) } }
                                                ) {
                                                    Box(
                                                        modifier = Modifier.size(32.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("Da", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier.size(32.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = when (index) {
                                                            0 -> "⌂"
                                                            1 -> "☆"
                                                            3 -> "◇"
                                                            else -> "●"
                                                        },
                                                        style = androidx.compose.ui.text.TextStyle(
                                                            fontSize = 20.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    label = { if (label.isNotBlank()) Text(label) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                        state.error?.let { errorMessage ->
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(errorMessage, color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = viewModel::refresh) { Text("Riprova") }
                            }
                        }
                        state.notice?.let { notice ->
                            Text(notice, color = Color(0xFFCBFF3D), modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        if (state.isLoading && state.deviceId.isEmpty()) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                            }
                        } else {
                            val group = state.groups.getOrNull(selectedGroupIndex)
                            when (selectedTab) {
                                0 -> GroupLeaderboardScreen(
                                    group = group ?: FriendGroup(
                                        inviteCode = "NESSUNO",
                                        name = "RANKLY",
                                        createdByDeviceId = state.deviceId
                                    ),
                                    groups = state.groups,
                                    selectedGroupIndex = selectedGroupIndex,
                                    onSelectGroup = { selectedGroupIndex = it },
                                    currentDeviceId = state.deviceId,
                                    members = group?.id?.let { state.groupMembers[it] }.orEmpty(),
                                    entries = group?.id?.let { state.leaderboards[it] }.orEmpty(),
                                    isLoading = state.isLoading,
                                    onRefresh = viewModel::refresh,
                                    onCreateSubject = {
                                        formTarget = FormTarget(group, RatingFormMode.Create)
                                    },
                                    onOpenSubject = { detailSubject = it },
                                    onRateSubject = {
                                        formTarget = FormTarget(group, RatingFormMode.Contribute(it))
                                    }
                                )
                                1 -> PendingSubjectsScreen(
                                    subjects = state.pendingSubjects[group?.id].orEmpty(),
                                    groups = state.groups,
                                    onOpenSubject = { subject ->
                                        val ownerGroup = state.groups.firstOrNull { it.id == subject.groupId }
                                        formTarget = FormTarget(ownerGroup, RatingFormMode.Contribute(subject))
                                    }
                                )
                                3 -> GroupInfoScreen(
                                    group = group,
                                    deviceId = state.deviceId,
                                    onLeave = { selected ->
                                        viewModel.leaveGroup(selected.inviteCode)
                                        selectedTab = 0
                                    },
                                    onJoinOrCreate = { groupDialog = true },
                                    onManage = { groupToManage = it }
                                )
                                4 -> ProfileScreen(
                                    state = state,
                                    nickname = nickname,
                                    onNicknameChange = { nickname = it },
                                    onSaveNickname = { viewModel.saveNickname(nickname) },
                                        onAvatarChange = viewModel::saveAvatar,
                                    onRefresh = viewModel::refresh,
                                    onJoinOrCreateGroup = { groupDialog = true }
                                )
                                else -> GroupLeaderboardScreen(
                                    group = group ?: FriendGroup(inviteCode = "NESSUNO", name = "RANKLY", createdByDeviceId = state.deviceId),
                                    groups = state.groups,
                                    selectedGroupIndex = selectedGroupIndex,
                                    onSelectGroup = { selectedGroupIndex = it },
                                    currentDeviceId = state.deviceId,
                                    members = group?.id?.let { state.groupMembers[it] }.orEmpty(),
                                    entries = group?.id?.let { state.leaderboards[it] }.orEmpty(),
                                    isLoading = state.isLoading,
                                    onRefresh = viewModel::refresh,
                                    onCreateSubject = { formTarget = FormTarget(group, RatingFormMode.Create) },
                                    onOpenSubject = { detailSubject = it },
                                    onRateSubject = { formTarget = FormTarget(group, RatingFormMode.Contribute(it)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (groupDialog) {
        GroupAccessDialog(
            isSubmitting = state.isSubmitting,
            onDismiss = { groupDialog = false },
            onJoin = { code ->
                viewModel.joinGroup(code)
                groupDialog = false
            },
            onCreate = { name ->
                viewModel.createGroup(name)
                groupDialog = false
            }
        )
    }
}

@Composable
private fun GroupManagementScreen(
    group: FriendGroup,
    isSubmitting: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (
        name: String,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        scaleMax: Double,
        logoUri: String?,
        commentsEnabled: Boolean
    ) -> Unit
) {
    var name by rememberSaveable(group.id) { mutableStateOf(group.name) }
    var cat1Label by rememberSaveable(group.id) { mutableStateOf(group.cat1Label) }
    var cat2Label by rememberSaveable(group.id) { mutableStateOf(group.cat2Label) }
    var bonusLabel by rememberSaveable(group.id) { mutableStateOf(group.bonusLabel) }
    var scaleText by rememberSaveable(group.id) { mutableStateOf(group.scaleMax.toString()) }
    var logoUri by rememberSaveable(group.id) { mutableStateOf(group.logoUri.orEmpty()) }
    var commentsEnabled by rememberSaveable(group.id) { mutableStateOf(group.commentsEnabled) }
    val context = LocalContext.current
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            logoUri = it.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1326))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.size(48.dp), shape = androidx.compose.foundation.shape.CircleShape) {
                Text("←", color = Color.White)
            }
            Text(
                "Gestisci gruppo",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
        }
        Text("Codice invito: ${group.inviteCode}", color = Color(0xFFCBFF3D), fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LocalImage(uri = logoUri, modifier = Modifier.size(72.dp))
            OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                Text(if (logoUri.isBlank()) "Carica logo" else "Cambia logo")
            }
        }
        OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome del gruppo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cat1Label, { cat1Label = it.take(50) }, label = { Text("Nome categoria 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cat2Label, { cat2Label = it.take(50) }, label = { Text("Nome categoria 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(bonusLabel, { bonusLabel = it.take(50) }, label = { Text("Etichetta bonus") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            scaleText,
            { scaleText = it.filter { character -> character.isDigit() || character == '.' }.take(4) },
            label = { Text("Scala massima") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Commenti nelle valutazioni")
            Switch(
                checked = commentsEnabled,
                onCheckedChange = { commentsEnabled = it },
                colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFCBFF3D))
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                onSave(
                    name,
                    cat1Label,
                    cat2Label,
                    bonusLabel,
                    scaleText.toDoubleOrNull()?.takeIf { it in 1.0..20.0 } ?: 11.0,
                    logoUri.ifBlank { null },
                    commentsEnabled
                )
            },
            enabled = !isSubmitting && name.isNotBlank() && cat1Label.isNotBlank() && cat2Label.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isSubmitting) "Salvataggio…" else "Salva impostazioni")
        }
    }
}

@Composable
private fun FirstLaunchScreen(
    isSubmitting: Boolean,
    error: String?,
    onCreate: (name: String, nickname: String, avatarUri: String, logoUri: String, cat1Label: String, cat2Label: String, bonusLabel: String, scaleMax: Double, bonusEnabled: Boolean, commentsEnabled: Boolean) -> Unit,
    onJoin: (code: String, nickname: String, avatarUri: String, anonymous: Boolean) -> Unit
) {
    var modeCreate by rememberSaveable { mutableStateOf(true) }
    var nickname by rememberSaveable { mutableStateOf("") }
    var groupName by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var cat1Label by rememberSaveable { mutableStateOf("Categoria 1") }
    var cat2Label by rememberSaveable { mutableStateOf("Categoria 2") }
    var bonusLabel by rememberSaveable { mutableStateOf("Bonus") }
    var scaleText by rememberSaveable { mutableStateOf("11") }
    var logoUri by rememberSaveable { mutableStateOf("") }
    var avatarUri by rememberSaveable { mutableStateOf("") }
    var bonusEnabled by rememberSaveable { mutableStateOf(true) }
    var commentsEnabled by rememberSaveable { mutableStateOf(true) }
    var anonymousJoin by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            logoUri = it.toString()
        }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}
            avatarUri = it.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Benvenuto in RANKLY", color = Color(0xFFCBFF3D), style = MaterialTheme.typography.labelLarge)
        Text(
            "Inizia una nuova bacheca o unisciti a un gruppo.",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        OutlinedTextField(
            value = nickname,
            onValueChange = { nickname = it.take(50) },
            label = { Text(if (anonymousJoin) "Nickname locale (opzionale)" else "Il tuo nickname") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LocalImage(
                uri = avatarUri,
                modifier = Modifier.size(64.dp)
            )
            OutlinedButton(onClick = { avatarPicker.launch("image/*") }) {
                Text(if (avatarUri.isBlank()) "Carica avatar" else "Cambia avatar")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (modeCreate) {
                Button(onClick = { modeCreate = true }, modifier = Modifier.weight(1f)) { Text("Crea gruppo") }
                OutlinedButton(onClick = { modeCreate = false }, modifier = Modifier.weight(1f)) { Text("Unisciti") }
            } else {
                OutlinedButton(onClick = { modeCreate = true }, modifier = Modifier.weight(1f)) { Text("Crea gruppo") }
                Button(onClick = { modeCreate = false }, modifier = Modifier.weight(1f)) { Text("Unisciti") }
            }
        }

        if (modeCreate) {
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it.take(80) },
                label = { Text("Nome del gruppo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Logo del gruppo", color = Color(0xFFB8C1DD), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LocalImage(uri = logoUri, modifier = Modifier.size(72.dp))
                OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                    Text(if (logoUri.isBlank()) "Carica logo" else "Cambia logo")
                }
            }
            OutlinedTextField(
                value = cat1Label,
                onValueChange = { cat1Label = it.take(50) },
                label = { Text("Nome categoria 1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = cat2Label,
                onValueChange = { cat2Label = it.take(50) },
                label = { Text("Nome categoria 2") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bonusLabel,
                onValueChange = { bonusLabel = it.take(50) },
                label = { Text("Etichetta bonus") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = scaleText,
                onValueChange = { value -> scaleText = value.filter { it.isDigit() || it == '.' }.take(4) },
                label = { Text("Scala massima (es. 11)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF171F36),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Queste impostazioni saranno usate da tutte le valutazioni del gruppo.", color = Color(0xFFB8C1DD))
                    Text(
                        "Scala votazioni: 0.0 - ${scaleText.ifBlank { "11" }}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Punto bonus")
                        Switch(
                            checked = bonusEnabled,
                            onCheckedChange = { bonusEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFCBFF3D))
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Commenti nelle valutazioni")
                        Switch(
                            checked = commentsEnabled,
                            onCheckedChange = { commentsEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFCBFF3D))
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val scaleMax = scaleText.toDoubleOrNull()?.takeIf { it in 1.0..20.0 } ?: 11.0
                    onCreate(
                        groupName,
                        nickname,
                        avatarUri,
                        logoUri,
                        cat1Label,
                        cat2Label,
                        bonusLabel,
                        scaleMax,
                        bonusEnabled,
                        commentsEnabled
                    )
                },
                enabled = !isSubmitting && groupName.isNotBlank() && cat1Label.isNotBlank() && cat2Label.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Crea gruppo")
            }
        } else {
            OutlinedTextField(
                value = inviteCode,
                onValueChange = { inviteCode = it.uppercase().take(12) },
                label = { Text("Codice invito") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Entra come votante anonimo", fontWeight = FontWeight.Bold)
                    Text("Il tuo ID resta privato nel wall.", color = Color(0xFF9DA8C5), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = anonymousJoin,
                    onCheckedChange = { anonymousJoin = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFCBFF3D))
                )
            }
            Button(
                onClick = { onJoin(inviteCode, nickname, avatarUri, anonymousJoin) },
                enabled = !isSubmitting && inviteCode.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Unisciti al gruppo")
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
internal fun LocalImage(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = if (uri.isBlank()) null else {
        androidx.compose.runtime.remember(uri) {
            try {
                context.contentResolver.openInputStream(Uri.parse(uri)).use { stream ->
                    stream?.let(BitmapFactory::decodeStream)
                }
            } catch (_: Exception) {
                null
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(CircleShape)
        )
    } else {
        Box(
            modifier = modifier.clip(CircleShape).background(Color(0xFF26324F)),
            contentAlignment = Alignment.Center
        ) {
            Text("+", color = Color(0xFFCBFF3D), fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun GroupAccessDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
    onCreate: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gruppi amici") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome nuovo gruppo") }, singleLine = true)
                Button(
                    onClick = { onCreate(name) },
                    enabled = !isSubmitting && name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Crea gruppo") }
                OutlinedTextField(code, { code = it.uppercase() }, label = { Text("Codice invito") }, singleLine = true)
                OutlinedButton(
                    onClick = { onJoin(code) },
                    enabled = !isSubmitting && code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Unisciti") }
                Text(
                    "Il codice generato alla creazione può essere condiviso con gli amici.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Chiudi") } }
    )
}
