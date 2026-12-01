package com.rankly.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import kotlinx.coroutines.launch

private data class FormTarget(
    val group: FriendGroup?,
    val mode: RatingFormMode
)

@Composable
fun RanklyRootScreen(viewModel: RanklyViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { state.groups.size + 1 })
    val coroutineScope = rememberCoroutineScope()
    var formTarget by remember { mutableStateOf<FormTarget?>(null) }
    var detailSubject by remember { mutableStateOf<SubjectInstance?>(null) }
    var awaitingFormResult by remember { mutableStateOf(false) }
    var groupDialog by rememberSaveable { mutableStateOf(false) }
    var nickname by rememberSaveable(state.nickname) { mutableStateOf(state.nickname) }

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

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                formTarget != null -> RatingFormScreen(
                    mode = formTarget!!.mode,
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
                        if (selected != null) formTarget = FormTarget(null, RatingFormMode.Contribute(selected))
                    }
                )
                else -> Scaffold { padding ->
                    Column(
                        modifier = Modifier.fillMaxSize().padding(padding)
                    ) {
                        Text(
                            text = "Rankly",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 8.dp)
                        )
                        if (state.groups.isNotEmpty()) {
                            ScrollableTabRow(
                                selectedTabIndex = pagerState.currentPage,
                                edgePadding = 12.dp
                            ) {
                                Tab(
                                    selected = pagerState.currentPage == 0,
                                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                                    text = { Text("Personale") }
                                )
                                state.groups.forEachIndexed { index, group ->
                                    Tab(
                                        selected = pagerState.currentPage == index + 1,
                                        onClick = {
                                            coroutineScope.launch { pagerState.animateScrollToPage(index + 1) }
                                        },
                                        text = { Text(group.name) }
                                    )
                                }
                            }
                        }
                        state.error?.let { errorMessage ->
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(errorMessage, color = MaterialTheme.colorScheme.error)
                                if (errorMessage.contains("Supabase non configurato")) {
                                    Text(
                                        "Imposta le chiavi in local.properties e configura lo schema descritto in supabase/schema.sql.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                OutlinedButton(onClick = viewModel::refresh) { Text("Riprova") }
                            }
                        }
                        state.notice?.let { notice ->
                            Text(
                                text = notice,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        if (state.isLoading && state.deviceId.isEmpty()) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                            }
                        } else {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.weight(1f)
                            ) { page ->
                                if (page == 0) {
                                    PersonalLeaderboardScreen(
                                        state = state,
                                        nickname = nickname,
                                        onNicknameChange = { nickname = it },
                                        onSaveNickname = { viewModel.saveNickname(nickname) },
                                        onRefresh = viewModel::refresh,
                                        onCreateSubject = {
                                            formTarget = FormTarget(null, RatingFormMode.Create)
                                        },
                                        onOpenSubject = { detailSubject = it },
                                        onJoinOrCreateGroup = { groupDialog = true }
                                    )
                                } else {
                                    val group = state.groups.getOrNull(page - 1) ?: return@HorizontalPager
                                    GroupLeaderboardScreen(
                                        group = group,
                                        entries = group.id?.let { state.leaderboards[it] }.orEmpty(),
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
                                }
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
