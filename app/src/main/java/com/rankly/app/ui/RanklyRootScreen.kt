package com.rankly.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rankly.app.domain.model.RatingFormMode
import com.rankly.app.ui.auth.AuthScreen
import com.rankly.app.ui.components.BannerTone
import com.rankly.app.ui.components.BrandLogo
import com.rankly.app.ui.components.ErrorState
import com.rankly.app.ui.components.InlineBanner
import com.rankly.app.ui.components.LoadingState
import com.rankly.app.ui.components.sunburst
import com.rankly.app.ui.dashboard.DashboardScreen
import com.rankly.app.ui.group.GroupInfoScreen
import com.rankly.app.ui.group.GroupSettingsScreen
import com.rankly.app.ui.onboarding.GroupSetupScreen
import com.rankly.app.ui.pending.PendingScreen
import com.rankly.app.ui.profile.ProfileScreen
import com.rankly.app.ui.rating.RatingFormScreen
import com.rankly.app.ui.rating.SubjectDetailScreen
import com.rankly.app.ui.theme.PoorksBrushes
import com.rankly.app.ui.theme.PoorksColors
import kotlinx.coroutines.launch

/**
 * Radice dell'app: sceglie tra configurazione mancante, verifica dell'accesso, accesso/registrazione,
 * caricamento iniziale, account senza gruppi, errore bloccante e app principale (tab + stack di
 * destinazioni), e mostra gli esiti delle operazioni come snackbar.
 */
@Composable
fun RanklyRootScreen(viewModel: RanklyViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val backStack = rememberSaveable(saver = RouteStackSaver) { mutableStateListOf<Route>() }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(MainTab.Dashboard.ordinal) }
    val selectedTab = MainTab.entries[selectedTabIndex.coerceIn(0, MainTab.entries.lastIndex)]
    val stateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    fun navigate(route: Route) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    fun removeRoutes(predicate: (Route) -> Boolean) {
        val removed = backStack.filter(predicate)
        backStack.removeAll(predicate)
        removed.forEach { stateHolder.removeState(it.key) }
    }

    fun popRoute() {
        if (backStack.isNotEmpty()) {
            val removed = backStack.removeAt(backStack.lastIndex)
            stateHolder.removeState(removed.key)
        }
    }

    // Esiti delle operazioni: navigazione conseguente + snackbar. La snackbar usa uno scope
    // esterno, così non viene annullata quando l'esito viene consumato.
    LaunchedEffect(state.outcome) {
        val outcome = state.outcome ?: return@LaunchedEffect
        if (outcome is OperationOutcome.Success) {
            when (outcome.action) {
                UserAction.CREATE_SUBJECT, UserAction.SUBMIT_RATING ->
                    removeRoutes { it is Route.Rate || it is Route.CreateSubject }
                UserAction.UPDATE_GROUP -> removeRoutes { it is Route.GroupSettings }
                UserAction.CREATE_GROUP, UserAction.JOIN_GROUP -> {
                    removeRoutes { it is Route.AddGroup }
                    selectedTabIndex = MainTab.Dashboard.ordinal
                }
                UserAction.LEAVE_GROUP -> {
                    removeRoutes { true }
                    selectedTabIndex = MainTab.Dashboard.ordinal
                }
                UserAction.DELETE_SUBJECT -> removeRoutes { it is Route.Detail || it is Route.Rate }
                // Accesso, registrazione e uscita cambiano account: si riparte dalla Classifica.
                UserAction.REGISTER, UserAction.LOGIN, UserAction.LOGOUT -> {
                    removeRoutes { true }
                    selectedTabIndex = MainTab.Dashboard.ordinal
                }
                UserAction.CHANGE_PASSWORD, UserAction.UPDATE_PROFILE, UserAction.UPDATE_MEMBERSHIP -> Unit
            }
        }
        showMessage(outcome.message)
        viewModel.consumeOutcome()
    }

    val showingMainApp = state.isConfigured && state.authStatus == AuthStatus.SIGNED_IN &&
        !state.isInitialLoading && !state.needsOnboarding &&
        (state.hasLoadedOnce || state.loadError == null)
    BackHandler(enabled = showingMainApp && (backStack.isNotEmpty() || selectedTab != MainTab.Dashboard)) {
        if (backStack.isNotEmpty()) {
            popRoute()
        } else {
            selectedTabIndex = MainTab.Dashboard.ordinal
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PoorksBrushes.Background)
    ) {
        when {
            !state.isConfigured -> ErrorState(
                title = "Supabase non configurato",
                message = "Inserisci SUPABASE_URL e SUPABASE_ANON_KEY in local.properties ed esegui supabase/schema.sql, poi ricompila l'app.",
                modifier = Modifier.statusBarsPadding()
            )
            state.authStatus == AuthStatus.CHECKING && state.authError != null -> ErrorState(
                title = "Impossibile verificare l'accesso",
                message = state.authError.orEmpty(),
                onAction = viewModel::retrySessionCheck,
                modifier = Modifier.statusBarsPadding()
            )
            state.authStatus == AuthStatus.CHECKING -> SplashState()
            state.authStatus == AuthStatus.SIGNED_OUT -> AuthScreen(
                hasLegacyProfile = state.hasLegacyProfile,
                legacyNickname = state.nickname,
                isSubmitting = state.isSubmitting,
                onLogin = viewModel::login,
                onRegister = viewModel::register
            )
            state.isInitialLoading -> SplashState()
            state.needsOnboarding -> GroupSetupScreen(
                nickname = state.nickname,
                avatar = state.avatar,
                isSubmitting = state.isSubmitting,
                onBack = null,
                onAvatarPicked = viewModel::saveAvatar,
                onCreate = viewModel::createGroup,
                onJoin = viewModel::joinGroup,
                onMessage = showMessage,
                onLogout = viewModel::logout
            )
            !state.hasLoadedOnce && state.loadError != null -> ErrorState(
                title = "Impossibile caricare i gruppi",
                message = state.loadError.orEmpty(),
                onAction = viewModel::refresh,
                modifier = Modifier.statusBarsPadding()
            )
            else -> {
                val route = backStack.lastOrNull()
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        // In avanti se la destinazione di partenza è ancora nello stack (push), indietro altrimenti.
                        val initial = initialState
                        val forward = targetState != null && (initial == null || backStack.contains(initial))
                        (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { width -> if (forward) width / 6 else -width / 6 })
                            .togetherWith(fadeOut(tween(160)))
                    },
                    label = "route"
                ) { target ->
                    stateHolder.SaveableStateProvider(target?.key ?: "main") {
                        when (target) {
                            null -> MainApp(
                                state = state,
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTabIndex = it.ordinal },
                                navigate = ::navigate,
                                viewModel = viewModel,
                                showMessage = showMessage
                            )
                            is Route.Detail -> {
                                val board = state.boardForSubject(target.subjectId)
                                val entry = board?.entryFor(target.subjectId)
                                if (board == null || entry == null) {
                                    MissingContent(onBack = ::popRoute)
                                } else {
                                    SubjectDetailScreen(
                                        board = board,
                                        entry = entry,
                                        deviceId = state.deviceId,
                                        isSubmitting = state.isSubmitting,
                                        onBack = ::popRoute,
                                        onRate = { navigate(Route.Rate(target.subjectId)) },
                                        onDelete = { viewModel.deleteSubject(target.subjectId) }
                                    )
                                }
                            }
                            is Route.Rate -> {
                                val board = state.boardForSubject(target.subjectId)
                                val entry = board?.entryFor(target.subjectId)
                                if (board == null || entry == null) {
                                    MissingContent(onBack = ::popRoute)
                                } else {
                                    RatingFormScreen(
                                        mode = RatingFormMode.Contribute(entry.subject),
                                        group = board.group,
                                        existingRating = board.myRating(target.subjectId, state.deviceId),
                                        defaultAnonymous = board.myMembership?.isAnonymous == true,
                                        notes = board.ratingsFor(target.subjectId).filter { !it.note.isNullOrBlank() },
                                        members = board.members,
                                        deviceId = state.deviceId,
                                        isSubmitting = state.isSubmitting,
                                        onBack = ::popRoute,
                                        onSubmit = { _, _, _, input -> viewModel.submitRating(target.subjectId, input) }
                                    )
                                }
                            }
                            is Route.CreateSubject -> {
                                val board = state.board(target.groupId)
                                if (board == null || !board.group.isAdmin(state.deviceId)) {
                                    MissingContent(onBack = ::popRoute)
                                } else {
                                    RatingFormScreen(
                                        mode = RatingFormMode.Create,
                                        group = board.group,
                                        existingRating = null,
                                        defaultAnonymous = board.myMembership?.isAnonymous == true,
                                        notes = emptyList(),
                                        members = board.members,
                                        deviceId = state.deviceId,
                                        isSubmitting = state.isSubmitting,
                                        onBack = ::popRoute,
                                        onSubmit = { name, subtitle, type, input ->
                                            viewModel.createSubject(target.groupId, name, subtitle, type, input)
                                        }
                                    )
                                }
                            }
                            is Route.GroupSettings -> {
                                val board = state.board(target.groupId)
                                if (board == null || !board.group.isAdmin(state.deviceId)) {
                                    MissingContent(onBack = ::popRoute)
                                } else {
                                    GroupSettingsScreen(
                                        board = board,
                                        isSubmitting = state.isSubmitting,
                                        onBack = ::popRoute,
                                        onSave = { draft -> viewModel.updateGroup(target.groupId, draft) },
                                        onMessage = showMessage
                                    )
                                }
                            }
                            Route.AddGroup -> GroupSetupScreen(
                                nickname = state.nickname,
                                avatar = state.avatar,
                                isSubmitting = state.isSubmitting,
                                onBack = ::popRoute,
                                onAvatarPicked = viewModel::saveAvatar,
                                onCreate = viewModel::createGroup,
                                onJoin = viewModel::joinGroup,
                                onMessage = showMessage
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = MaterialTheme.shapes.medium,
                containerColor = PoorksColors.CardHigh,
                contentColor = PoorksColors.TextPrimary,
                actionColor = PoorksColors.Pink
            )
        }
    }
}

/** App principale: Bottom Bar e le quattro sezioni, con stato salvato per ogni tab. */
@Composable
private fun MainApp(
    state: RanklyUiState,
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    navigate: (Route) -> Unit,
    viewModel: RanklyViewModel,
    showMessage: (String) -> Unit
) {
    val board = state.selectedBoard
    val isAdmin = board?.group?.isAdmin(state.deviceId) == true
    val tabStateHolder = rememberSaveableStateHolder()

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = PoorksColors.TextPrimary,
        bottomBar = {
            PoorksBottomBar(
                selected = selectedTab,
                pendingCount = board?.pending?.size ?: 0,
                isAdmin = isAdmin,
                onSelect = onSelectTab,
                onCenterAction = {
                    // Azione centrale contestuale al ruolo nel gruppo selezionato.
                    when {
                        board == null -> Unit
                        isAdmin -> navigate(Route.CreateSubject(board.groupId))
                        else -> {
                            val next = board.pending.firstOrNull()?.id
                            if (next != null) {
                                navigate(Route.Rate(next))
                            } else {
                                onSelectTab(MainTab.Pending)
                                showMessage("Nessun soggetto in attesa del tuo voto.")
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (board == null) {
            LoadingState(message = "Caricamento del gruppo…")
        } else {
            Crossfade(targetState = selectedTab, label = "tab") { tab ->
                tabStateHolder.SaveableStateProvider(tab.name) {
                    when (tab) {
                        MainTab.Dashboard -> DashboardScreen(
                            board = board,
                            groups = state.groups,
                            selectedGroupCode = state.selectedGroupCode,
                            deviceId = state.deviceId,
                            myNickname = state.nickname,
                            myAvatar = state.avatar,
                            isRefreshing = state.isRefreshing,
                            contentPadding = padding,
                            onSelectGroup = viewModel::selectGroup,
                            onRefresh = viewModel::refresh,
                            onOpenSubject = { navigate(Route.Detail(it)) },
                            onCreateSubject = { navigate(Route.CreateSubject(board.groupId)) },
                            onOpenPending = { onSelectTab(MainTab.Pending) },
                            onOpenProfile = { onSelectTab(MainTab.Profile) },
                            banner = statusBanner(state, viewModel::refresh)
                        )
                        MainTab.Pending -> PendingScreen(
                            board = board,
                            deviceId = state.deviceId,
                            myNickname = state.nickname,
                            myAvatar = state.avatar,
                            contentPadding = padding,
                            onRate = { navigate(Route.Rate(it)) },
                            onOpenProfile = { onSelectTab(MainTab.Profile) }
                        )
                        MainTab.Group -> GroupInfoScreen(
                            board = board,
                            deviceId = state.deviceId,
                            isSubmitting = state.isSubmitting,
                            contentPadding = padding,
                            onManage = { navigate(Route.GroupSettings(board.groupId)) },
                            onLeave = { viewModel.leaveGroup(board.groupId) },
                            onAddGroup = { navigate(Route.AddGroup) },
                            onToggleAnonymous = { viewModel.setMembershipAnonymous(board.groupId, it) },
                            onMessage = showMessage
                        )
                        MainTab.Profile -> ProfileScreen(
                            state = state,
                            contentPadding = padding,
                            onSaveNickname = viewModel::saveNickname,
                            onAvatarPicked = viewModel::saveAvatar,
                            onOpenVote = { navigate(Route.Detail(it)) },
                            onAddGroup = { navigate(Route.AddGroup) },
                            onRefresh = viewModel::refresh,
                            onMessage = showMessage,
                            onChangePassword = viewModel::changePassword,
                            onLogout = viewModel::logout
                        )
                    }
                }
            }
        }
    }
}

/** Avvisi non bloccanti mostrati in Dashboard (aggiornamento fallito, Realtime non disponibile). */
private fun statusBanner(state: RanklyUiState, onRetry: () -> Unit): (@Composable () -> Unit)? {
    val refreshError = state.loadError
    if (refreshError != null) {
        return {
            InlineBanner(
                message = "Aggiornamento non riuscito: $refreshError",
                tone = BannerTone.Warning,
                actionLabel = "Riprova",
                onAction = onRetry
            )
        }
    }
    val realtimeError = state.realtimeError
    if (realtimeError != null) {
        return { InlineBanner(message = realtimeError, tone = BannerTone.Info) }
    }
    return null
}

@Composable
private fun SplashState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .sunburst(centerFraction = Offset(0.5f, 0.42f), rays = 24, alpha = 0.1f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            BrandLogo(size = 132.dp)
            Text(
                text = "The Poorks App",
                color = PoorksColors.TextPrimary,
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center
            )
            CircularProgressIndicator(color = PoorksColors.Pink, trackColor = PoorksColors.CardHigh, strokeWidth = 4.dp)
        }
    }
}

@Composable
private fun MissingContent(onBack: () -> Unit) {
    ErrorState(
        title = "Contenuto non disponibile",
        message = "Il soggetto potrebbe essere stato eliminato oppure il gruppo non è più tra i tuoi.",
        actionLabel = "Torna indietro",
        onAction = onBack,
        modifier = Modifier.statusBarsPadding()
    )
}
