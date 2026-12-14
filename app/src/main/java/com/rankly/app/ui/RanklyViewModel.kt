package com.rankly.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rankly.app.data.local.UserPreferencesManager
import com.rankly.app.data.remote.AccountRepository
import com.rankly.app.data.remote.GroupRepository
import com.rankly.app.data.remote.RatingRepository
import com.rankly.app.data.remote.StoredSession
import com.rankly.app.data.remote.SupabaseClientProvider
import com.rankly.app.domain.AccountRules
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.MemberResolver
import com.rankly.app.domain.ScoreEngine
import com.rankly.app.domain.model.AccountProfile
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupDraft
import com.rankly.app.domain.model.GroupInsert
import com.rankly.app.domain.model.GroupMember
import com.rankly.app.domain.model.GroupMembership
import com.rankly.app.domain.model.GroupUpdate
import com.rankly.app.domain.model.MembershipUpsert
import com.rankly.app.domain.model.RankedSubject
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.RatingInput
import com.rankly.app.domain.model.RatingUpsert
import com.rankly.app.domain.model.SubjectInsert
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.SecureRandom
import java.time.Instant
import java.util.UUID

/**
 * Dati di un gruppo pronti per la UI: classifica, voti per soggetto, membri e soggetti da votare.
 */
data class GroupBoard(
    val group: FriendGroup,
    val entries: List<RankedSubject>,
    val ratingsBySubject: Map<String, List<Rating>>,
    val members: List<GroupMember>,
    val pending: List<SubjectInstance>,
    val myMembership: GroupMembership?,
    val totalVotes: Int
) {
    val groupId: String
        get() = group.id.orEmpty()

    /** Dopo il primo voto numero di categorie, scala e valori dei bonus non sono più modificabili. */
    val isStructureLocked: Boolean
        get() = totalVotes > 0

    val adminName: String
        get() = members.firstOrNull { it.isAdmin }?.displayName ?: MemberResolver.ADMIN_FALLBACK_NAME

    fun ratingsFor(subjectId: String): List<Rating> = ratingsBySubject[subjectId].orEmpty()

    fun entryFor(subjectId: String): RankedSubject? = entries.firstOrNull { it.subject.id == subjectId }

    fun myRating(subjectId: String, deviceId: String): Rating? =
        ratingsFor(subjectId).firstOrNull { it.deviceId == deviceId }
}

/**
 * Voto espresso da questo dispositivo, con il totale calcolato sulla scala del suo gruppo.
 * Include anche i voti anonimi (regola di visibilità della skill `rating-engine`).
 */
data class PersonalVote(
    val subject: SubjectInstance,
    val groupName: String,
    val rating: Rating,
    val total: Double,
    val maxTotal: Double,
    val isInJoinedGroup: Boolean
)

/** Operazioni avviate dall'utente: l'esito viene esposto una sola volta in [RanklyUiState.outcome]. */
enum class UserAction {
    REGISTER,
    LOGIN,
    LOGOUT,
    CHANGE_PASSWORD,
    CREATE_GROUP,
    JOIN_GROUP,
    UPDATE_GROUP,
    LEAVE_GROUP,
    CREATE_SUBJECT,
    SUBMIT_RATING,
    DELETE_SUBJECT,
    UPDATE_PROFILE,
    UPDATE_MEMBERSHIP
}

/**
 * Stato dell'accesso all'account:
 * - [CHECKING]: verifica della sessione salvata (splash, oppure errore con "Riprova");
 * - [SIGNED_OUT]: schermata di accesso / registrazione;
 * - [SIGNED_IN]: app principale con i gruppi dell'account.
 */
enum class AuthStatus { CHECKING, SIGNED_OUT, SIGNED_IN }

sealed interface OperationOutcome {
    val action: UserAction
    val message: String

    data class Success(override val action: UserAction, override val message: String) : OperationOutcome
    data class Failure(override val action: UserAction, override val message: String) : OperationOutcome
}

/**
 * Stato unico e immutabile dell'app (MVVM unidirezionale).
 *
 * - Accesso: [authStatus], con [authError] se la verifica della sessione non riesce (rete);
 *   [hasLegacyProfile] segnala gruppi e voti della versione senza account da conservare.
 * - Loading: [isInitialLoading] durante il primo caricamento, [isRefreshing] per gli aggiornamenti
 *   in background (non sostituiscono mai la schermata corrente).
 * - Error: [loadError] per il caricamento, [OperationOutcome.Failure] per le operazioni.
 * - Success: [groups], [boards] e [personalVotes].
 *
 * [deviceId] è l'ID dell'account (lo stesso su app e PWA), [nickname] il suo nickname univoco.
 */
data class RanklyUiState(
    val isConfigured: Boolean = true,
    val authStatus: AuthStatus = AuthStatus.CHECKING,
    val authError: String? = null,
    val hasLegacyProfile: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val loadError: String? = null,
    val realtimeError: String? = null,
    val runningAction: UserAction? = null,
    val outcome: OperationOutcome? = null,
    val deviceId: String = "",
    val nickname: String = "",
    val avatar: String = "",
    val savedGroupCodes: List<String> = emptyList(),
    val selectedGroupCode: String? = null,
    val groups: List<FriendGroup> = emptyList(),
    val boards: Map<String, GroupBoard> = emptyMap(),
    val personalVotes: List<PersonalVote> = emptyList()
) {
    val isSubmitting: Boolean
        get() = runningAction != null

    /**
     * Account senza gruppi: creazione o ingresso con codice invito. Richiede un caricamento
     * riuscito, perché i gruppi dell'account arrivano dal server: un errore di rete deve mostrare
     * "Riprova" e non la schermata di creazione (si rischierebbero gruppi duplicati).
     */
    val needsOnboarding: Boolean
        get() = isConfigured && authStatus == AuthStatus.SIGNED_IN && !isInitialLoading &&
            hasLoadedOnce && savedGroupCodes.isEmpty()

    val selectedGroup: FriendGroup?
        get() = groups.firstOrNull { it.inviteCode == selectedGroupCode } ?: groups.firstOrNull()

    val selectedBoard: GroupBoard?
        get() = selectedGroup?.id?.let { boards[it] }

    fun board(groupId: String): GroupBoard? = boards[groupId]

    fun boardForSubject(subjectId: String): GroupBoard? =
        boards.values.firstOrNull { board -> board.entries.any { it.subject.id == subjectId } }
}

class RanklyViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = UserPreferencesManager(application)
    private val groupRepository = GroupRepository()
    private val ratingRepository = RatingRepository()
    private val accountRepository = AccountRepository()
    private val random = SecureRandom()

    private val mutableState = MutableStateFlow(RanklyUiState())
    val uiState: StateFlow<RanklyUiState> = mutableState.asStateFlow()

    // Le richieste di ricarica sono servite in sequenza; CONFLATED accorpa le raffiche
    // (es. molti eventi Realtime) in un solo caricamento, senza sovrapposizioni.
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var realtimeJob: Job? = null
    private var sessionCheckJob: Job? = null

    init {
        viewModelScope.launch {
            bootstrap()
            refreshRequests.receiveAsFlow().collect { loadData() }
        }
    }

    fun refresh() {
        if (mutableState.value.isConfigured) refreshRequests.trySend(Unit)
    }

    fun selectGroup(inviteCode: String) {
        mutableState.update { it.copy(selectedGroupCode = inviteCode) }
        viewModelScope.launch { preferences.setSelectedGroupCode(inviteCode) }
    }

    /** Da chiamare dopo aver mostrato l'esito di un'operazione (snackbar/navigazione). */
    fun consumeOutcome() {
        mutableState.update { it.copy(outcome = null) }
    }

    // ---------------------------------------------------------------------------------------
    // Account: registrazione, accesso e logout
    // ---------------------------------------------------------------------------------------

    /**
     * Crea l'account con nickname univoco e password. Senza codice il database conserva gruppi,
     * voti e ruoli già presenti su questo dispositivo; con il codice di recupero della versione
     * precedente importa quel profilo (anche dopo una reinstallazione).
     */
    fun register(nickname: String, password: String, confirmation: String, recoveryCode: String) =
        runAction(UserAction.REGISTER) {
            val cleanNickname = nickname.trim()
            AccountRules.validateNickname(cleanNickname)?.let { throw UserFacingException(it) }
            AccountRules.validatePassword(password, confirmation)?.let { throw UserFacingException(it) }
            SupabaseClientProvider.ensureSession()
            // L'avatar locale appartiene al profilo di questo dispositivo: diventa quello dell'account.
            val localAvatar = preferences.avatarUriFlow.first().takeIf { it.startsWith("data:") }
            val account = accountRepository.register(
                nickname = cleanNickname,
                password = password,
                avatarData = localAvatar,
                recoveryCode = recoveryCode.trim().ifBlank { null }
            )
            signIn(account)
            "Account creato: benvenuto, ${account.nickname}!"
        }

    /** Accesso con nickname e password: ritrova gruppi, voti e ruoli dell'account su questo dispositivo. */
    fun login(nickname: String, password: String) = runAction(UserAction.LOGIN) {
        val cleanNickname = nickname.trim()
        if (cleanNickname.isEmpty() || password.isEmpty()) {
            throw UserFacingException("Inserisci nickname e password.")
        }
        SupabaseClientProvider.ensureSession()
        val account = accountRepository.login(cleanNickname, password)
            ?: throw UserFacingException("Nickname o password non corretti.")
        signIn(account)
        "Bentornato, ${account.nickname}!"
    }

    /** Logout: scollega questa sessione dall'account e rimuove i dati locali (anche senza rete). */
    fun logout() = runAction(UserAction.LOGOUT) {
        bestEffort { accountRepository.logout() }
        SupabaseClientProvider.signOut()
        signOutLocally()
        "Sei uscito dall'account."
    }

    /** Cambio password: le altre sessioni dell'account dovranno accedere con la nuova password. */
    fun changePassword(currentPassword: String, newPassword: String, confirmation: String) =
        runAction(UserAction.CHANGE_PASSWORD) {
            if (currentPassword.isEmpty()) throw UserFacingException("Inserisci la password attuale.")
            AccountRules.validatePassword(newPassword, confirmation)?.let { throw UserFacingException(it) }
            requireAccount()
            if (!accountRepository.changePassword(currentPassword, newPassword)) {
                throw UserFacingException("La password attuale non è corretta.")
            }
            "Password aggiornata: sugli altri dispositivi dovrai accedere di nuovo."
        }

    /** "Riprova" dopo una verifica dell'accesso non riuscita (es. avvio senza rete). */
    fun retrySessionCheck() {
        if (mutableState.value.authStatus != AuthStatus.CHECKING || sessionCheckJob?.isActive == true) return
        sessionCheckJob = viewModelScope.launch { checkSession() }
    }

    // ---------------------------------------------------------------------------------------
    // Gruppi
    // ---------------------------------------------------------------------------------------

    /** Crea un gruppo: chi lo crea ne diventa Amministratore (`created_by_device_id` = ID account). */
    fun createGroup(draft: GroupDraft) = runAction(UserAction.CREATE_GROUP) {
        GroupRules.validate(draft)?.let { throw UserFacingException(it) }
        val deviceId = authenticatedDeviceId()
        val clean = draft.normalized()
        val group = insertGroupWithUniqueCode { code ->
            GroupInsert(
                inviteCode = code,
                name = clean.name,
                createdByDeviceId = deviceId,
                categories = clean.categories,
                bonuses = clean.bonuses,
                scoreMax = clean.scoreMax,
                scoreStep = clean.scoreStep,
                logoUri = clean.logo,
                commentsEnabled = clean.commentsEnabled
            )
        }
        // La partecipazione dell'Amministratore viene creata dal database insieme al gruppo.
        rememberJoinedGroup(group)
        "Gruppo creato! Codice invito: ${group.inviteCode}"
    }

    /**
     * Ingresso tramite codice invito come Valutatore, con il nickname dell'account oppure in forma
     * anonima (il database impone comunque nickname e avatar dell'account alle righe non anonime).
     */
    fun joinGroup(inviteCode: String, anonymous: Boolean) = runAction(UserAction.JOIN_GROUP) {
        val code = inviteCode.trim().uppercase()
        if (code.isEmpty()) throw UserFacingException("Inserisci il codice invito.")
        val deviceId = authenticatedDeviceId()
        val state = mutableState.value
        val nicknameForGroup = if (anonymous) null else state.nickname.ifBlank { null }
        val avatarForGroup = if (anonymous) null else state.avatar.takeIf { it.startsWith("data:") }
        val group = try {
            groupRepository.joinByInviteCode(code, nicknameForGroup, avatarForGroup, anonymous, deviceId)
        } catch (exception: Exception) {
            if (exception.message.orEmpty().contains("Codice invito non valido", ignoreCase = true)) {
                throw UserFacingException("Nessun gruppo trovato con il codice $code.")
            }
            throw exception
        }
        rememberJoinedGroup(group)
        "Benvenuto in ${group.name}!"
    }

    /**
     * Salva le impostazioni del gruppo (solo Amministratore). I nomi di categorie e bonus sono
     * sempre modificabili e valgono per tutti i soggetti; la struttura di voto si blocca dopo il primo voto.
     */
    fun updateGroup(groupId: String, draft: GroupDraft) = runAction(UserAction.UPDATE_GROUP) {
        val group = requireGroup(groupId)
        requireAdmin(group, "Solo l'Amministratore può modificare le impostazioni del gruppo.")
        GroupRules.validate(draft)?.let { throw UserFacingException(it) }
        val clean = draft.normalized()
        // Verifica aggiornata sul database: un voto potrebbe essere arrivato dopo l'ultimo refresh.
        if (GroupRules.isStructureChanged(group, clean) && ratingRepository.groupHasRatings(groupId)) {
            throw UserFacingException(GroupRules.LOCKED_STRUCTURE_MESSAGE)
        }
        groupRepository.update(
            groupId,
            GroupUpdate(
                name = clean.name,
                categories = clean.categories,
                bonuses = clean.bonuses,
                scoreMax = clean.scoreMax,
                scoreStep = clean.scoreStep,
                logoUri = clean.logo,
                commentsEnabled = clean.commentsEnabled
            )
        )
        "Impostazioni del gruppo salvate."
    }

    /**
     * Lascia il gruppo: la partecipazione viene rimossa prima su Supabase (i gruppi dell'account
     * sono sincronizzati tra dispositivi, quindi altrimenti ricomparirebbe) e poi localmente.
     */
    fun leaveGroup(groupId: String) = runAction(UserAction.LEAVE_GROUP) {
        val group = requireGroup(groupId)
        val deviceId = authenticatedDeviceId()
        groupRepository.removeMember(groupId, deviceId)
        preferences.removeGroupCode(group.inviteCode)
        mutableState.update { state ->
            val remaining = state.groups.filterNot { it.id == groupId }
            state.copy(
                savedGroupCodes = state.savedGroupCodes - group.inviteCode,
                groups = remaining,
                boards = state.boards - groupId,
                selectedGroupCode = state.selectedGroupCode?.takeIf { it != group.inviteCode }
                    ?: remaining.firstOrNull()?.inviteCode
            )
        }
        mutableState.value.selectedGroupCode?.let { preferences.setSelectedGroupCode(it) }
        "Hai lasciato ${group.name}."
    }

    /** Cambia la modalità di partecipazione: da anonimo nickname e avatar non vengono condivisi. */
    fun setMembershipAnonymous(groupId: String, anonymous: Boolean) = runAction(UserAction.UPDATE_MEMBERSHIP) {
        requireGroup(groupId)
        val deviceId = authenticatedDeviceId()
        groupRepository.upsertMember(membershipPayload(groupId, deviceId, anonymous))
        if (anonymous) "Ora partecipi in forma anonima." else "Ora partecipi con il tuo nickname."
    }

    // ---------------------------------------------------------------------------------------
    // Soggetti e voti
    // ---------------------------------------------------------------------------------------

    /** Pagina Voto in modalità Create: solo l'Amministratore propone soggetti e assegna il primo voto. */
    fun createSubject(
        groupId: String,
        name: String,
        subtitle: String,
        type: SubjectType,
        input: RatingInput
    ) = runAction(UserAction.CREATE_SUBJECT) {
        val group = requireGroup(groupId)
        val deviceId = requireAdmin(
            group,
            "Solo l'Amministratore del gruppo può proporre nuovi soggetti."
        )
        val cleanName = name.trim()
        if (cleanName.isEmpty()) throw UserFacingException("Inserisci il nome del soggetto.")
        if (cleanName.length > GroupRules.MAX_SUBJECT_NAME_LENGTH) {
            throw UserFacingException("Il nome può avere al massimo ${GroupRules.MAX_SUBJECT_NAME_LENGTH} caratteri.")
        }
        validateInput(input, group)
        val subject = ratingRepository.createSubject(
            SubjectInsert(
                groupId = groupId,
                name = cleanName,
                subtitle = subtitle.trim().take(GroupRules.MAX_SUBTITLE_LENGTH).ifBlank { null },
                subjectType = type,
                createdByDeviceId = deviceId
            )
        )
        val subjectId = subject.id ?: throw UserFacingException("Il soggetto è stato creato senza identificativo.")
        try {
            saveRating(subjectId, group, input)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            // Senza il primo voto un nuovo tentativo creerebbe un duplicato: annulla la creazione.
            bestEffort { ratingRepository.deleteSubject(subjectId) }
            throw exception
        }
        "\"$cleanName\" proposto al gruppo!"
    }

    /** Pagina Voto in modalità Contribute: upsert del voto del dispositivo (Admin e Valutatori). */
    fun submitRating(subjectId: String, input: RatingInput) = runAction(UserAction.SUBMIT_RATING) {
        val board = mutableState.value.boardForSubject(subjectId)
            ?: throw UserFacingException("Questo soggetto non è più disponibile.")
        val deviceId = authenticatedDeviceId()
        val alreadyVoted = board.myRating(subjectId, deviceId) != null
        saveRating(subjectId, board.group, input)
        if (alreadyVoted) "Voto aggiornato." else "Voto salvato!"
    }

    /** Moderazione: solo l'Amministratore può eliminare un soggetto (e i relativi voti). */
    fun deleteSubject(subjectId: String) = runAction(UserAction.DELETE_SUBJECT) {
        val board = mutableState.value.boardForSubject(subjectId)
            ?: throw UserFacingException("Questo soggetto non è più disponibile.")
        requireAdmin(board.group, "Solo l'Amministratore può eliminare i soggetti.")
        val name = board.entryFor(subjectId)?.subject?.name ?: "Soggetto"
        ratingRepository.deleteSubject(subjectId)
        "\"$name\" eliminato."
    }

    // ---------------------------------------------------------------------------------------
    // Profilo
    // ---------------------------------------------------------------------------------------

    /**
     * Cambia il nickname dell'account: il database ne verifica l'unicità e lo aggiorna in tutti
     * i gruppi e nelle note non anonime, anche su app e PWA già connesse.
     */
    fun saveNickname(nickname: String) = runAction(UserAction.UPDATE_PROFILE) {
        val clean = nickname.trim()
        AccountRules.validateNickname(clean)?.let { throw UserFacingException(it) }
        requireAccount()
        applyAccountProfile(accountRepository.updateNickname(clean))
        "Nickname aggiornato."
    }

    /**
     * [dataUri] è la miniatura prodotta da `ImageCodec`: viene salvata sull'account, quindi
     * ricompare su ogni dispositivo dopo l'accesso ed è propagata ai gruppi non anonimi.
     */
    fun saveAvatar(dataUri: String) = runAction(UserAction.UPDATE_PROFILE) {
        requireAccount()
        applyAccountProfile(accountRepository.updateAvatar(dataUri.takeIf { it.startsWith("data:") }))
        "Avatar aggiornato."
    }

    // ---------------------------------------------------------------------------------------
    // Caricamento dati
    // ---------------------------------------------------------------------------------------

    /** Avvio: mostra subito il profilo salvato e verifica la sessione dell'account. */
    private suspend fun bootstrap() {
        if (!SupabaseClientProvider.isConfigured) {
            mutableState.update { it.copy(isConfigured = false, isInitialLoading = false) }
            return
        }
        try {
            val nickname = preferences.nicknameFlow.first()
            val avatar = preferences.avatarUriFlow.first()
            val codes = preferences.joinedGroupCodesFlow.first().toList()
            val selected = preferences.selectedGroupCodeFlow.first()
            mutableState.update {
                it.copy(
                    nickname = nickname,
                    avatar = avatar,
                    savedGroupCodes = codes,
                    selectedGroupCode = selected
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            // Senza i dati locali l'accesso resta possibile: i gruppi arrivano dal server.
        }
        checkSession()
    }

    /**
     * Verifica la sessione Supabase salvata: se è collegata a un account apre l'app, altrimenti
     * mostra accesso/registrazione. Gli errori di rete lasciano lo stato CHECKING con "Riprova",
     * senza creare nuove sessioni che farebbero perdere l'identità della versione precedente.
     */
    private suspend fun checkSession() {
        mutableState.update { it.copy(authStatus = AuthStatus.CHECKING, authError = null) }
        try {
            val storedSession = SupabaseClientProvider.storedSession()
            val account = when (storedSession) {
                StoredSession.ABSENT -> null
                StoredSession.UNREACHABLE -> throw IOException("Supabase non raggiungibile.")
                StoredSession.PRESENT -> accountRepository.currentAccount()
            }
            if (account != null) {
                signIn(account)
                refreshRequests.trySend(Unit)
                return
            }
            // Un account salvato ma non più collegato (logout altrove o password cambiata) va rifatto.
            val sessionExpired = preferences.getAccountUserId() != null
            if (sessionExpired) preferences.clearAccount()
            // Gruppi e voti della versione senza account si conservano solo dalla stessa sessione.
            val legacyProfile = storedSession == StoredSession.PRESENT && preferences.hasLegacyProfile()
            mutableState.update {
                RanklyUiState(
                    authStatus = AuthStatus.SIGNED_OUT,
                    hasLegacyProfile = legacyProfile,
                    isInitialLoading = false,
                    // Il nickname della versione senza account è proposto nella registrazione.
                    nickname = if (legacyProfile) it.nickname else "",
                    outcome = if (sessionExpired) {
                        OperationOutcome.Failure(UserAction.LOGIN, SESSION_EXPIRED_MESSAGE)
                    } else {
                        null
                    }
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            mutableState.update {
                it.copy(authError = exception.toUserMessage("Impossibile verificare l'accesso."))
            }
        }
    }

    /** Completa registrazione o accesso: salva l'account e prepara il caricamento dei suoi gruppi. */
    private suspend fun signIn(account: AccountProfile) {
        preferences.saveAccount(account)
        val codes = preferences.joinedGroupCodesFlow.first().toList()
        val selected = preferences.selectedGroupCodeFlow.first()
        mutableState.update {
            it.copy(
                authStatus = AuthStatus.SIGNED_IN,
                authError = null,
                hasLegacyProfile = false,
                isInitialLoading = true,
                isRefreshing = false,
                hasLoadedOnce = false,
                loadError = null,
                realtimeError = null,
                deviceId = account.userId,
                nickname = account.nickname,
                avatar = account.avatarData.orEmpty(),
                savedGroupCodes = codes,
                selectedGroupCode = selected,
                groups = emptyList(),
                boards = emptyMap(),
                personalVotes = emptyList()
            )
        }
    }

    /**
     * Torna alla schermata di accesso eliminando i dati dell'account dal dispositivo.
     * L'operazione in corso resta visibile finché [runAction] non ne pubblica l'esito.
     */
    private suspend fun signOutLocally() {
        realtimeJob?.cancel()
        realtimeJob = null
        preferences.clearAccount()
        mutableState.update {
            RanklyUiState(
                authStatus = AuthStatus.SIGNED_OUT,
                isInitialLoading = false,
                runningAction = it.runningAction
            )
        }
    }

    /**
     * Carica i dati dell'account. L'elenco dei gruppi è quello delle partecipazioni su Supabase:
     * comprende i gruppi aggiunti dalla PWA o da un altro telefono e perde quelli lasciati altrove.
     * I codici salvati in DataStore sono solo una copia per l'avvio.
     */
    private suspend fun loadData() {
        if (mutableState.value.authStatus != AuthStatus.SIGNED_IN) return
        mutableState.update { it.copy(isRefreshing = true) }
        try {
            val account = requireAccount()
            val deviceId = account.userId
            applyAccountProfile(account)
            val localCodes = preferences.joinedGroupCodesFlow.first()
            val accountGroups = groupRepository.groupsForMember(deviceId).filter { it.id != null }
            val snapshot = loadSnapshot(deviceId, accountGroups)
            // Logout o cambio di account durante il caricamento: i dati letti non vanno applicati.
            if (!isSignedInAs(deviceId)) return

            // Rilegge i codici locali: un gruppo lasciato durante il caricamento non deve ricomparire
            // e uno creato o raggiunto nel frattempo resta visibile finché il server non lo restituisce.
            val latestCodes = preferences.joinedGroupCodesFlow.first()
            val leftDuringLoad = localCodes - latestCodes
            val addedDuringLoad = latestCodes - localCodes
            val serverCodes = accountGroups.map { it.inviteCode }.toSet()
            val codes = (serverCodes - leftDuringLoad) + addedDuringLoad
            preferences.replaceGroupCodes(codes)
            val boards = snapshot.boards.filterValues { it.group.inviteCode in codes }

            mutableState.update { state ->
                val groups = accountGroups.filter { it.inviteCode in codes } +
                    state.groups.filter { it.inviteCode in addedDuringLoad && it.inviteCode !in serverCodes }
                val selected = state.selectedGroupCode?.takeIf { it in codes }
                    ?: groups.firstOrNull()?.inviteCode
                state.copy(
                    isInitialLoading = false,
                    isRefreshing = false,
                    hasLoadedOnce = true,
                    loadError = null,
                    deviceId = deviceId,
                    savedGroupCodes = codes.toList(),
                    selectedGroupCode = selected,
                    groups = groups,
                    boards = boards,
                    personalVotes = snapshot.personalVotes
                )
            }
            startRealtime()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (expired: SessionExpiredException) {
            signOutLocally()
            mutableState.update {
                it.copy(outcome = OperationOutcome.Failure(UserAction.LOGIN, SESSION_EXPIRED_MESSAGE))
            }
        } catch (exception: Exception) {
            mutableState.update {
                it.copy(
                    isInitialLoading = false,
                    isRefreshing = false,
                    loadError = exception.toUserMessage("Impossibile caricare i dati.")
                )
            }
        }
    }

    private class Snapshot(
        val boards: Map<String, GroupBoard>,
        val personalVotes: List<PersonalVote>
    )

    /** Carica in parallelo soggetti, voti e membri dei [groups] con query filtrate per gruppo/account. */
    private suspend fun loadSnapshot(deviceId: String, groups: List<FriendGroup>): Snapshot = coroutineScope {
        val groupIds = groups.mapNotNull { it.id }

        val subjectsRequest = async { ratingRepository.subjectsForGroups(groupIds) }
        val membershipsRequest = async { groupRepository.membersOf(groupIds) }
        val myRatingsRequest = async { ratingRepository.ratingsByDevice(deviceId) }
        val subjects = subjectsRequest.await()
        val groupRatings = ratingRepository.ratingsForSubjects(subjects.mapNotNull { it.id })
        val memberships = membershipsRequest.await()
        val myRatings = myRatingsRequest.await()

        val boards = groups.mapNotNull { group ->
            group.id?.let { id -> id to buildBoard(group, subjects, groupRatings, memberships, deviceId) }
        }.toMap()

        // Voti personali anche nei gruppi lasciati: recupera soggetti e gruppi mancanti.
        val subjectsById = subjects.mapNotNull { subject -> subject.id?.let { it to subject } }.toMap()
        val extraSubjects = ratingRepository.subjectsByIds(
            myRatings.map { it.subjectInstanceId }.filterNot { subjectsById.containsKey(it) }
        )
        val allSubjects = subjectsById + extraSubjects.mapNotNull { subject -> subject.id?.let { it to subject } }
        val joinedGroups = groups.mapNotNull { group -> group.id?.let { it to group } }.toMap()
        val extraGroups = groupRepository.findByIds(
            extraSubjects.mapNotNull { it.groupId }.filterNot { joinedGroups.containsKey(it) }.distinct()
        )
        val allGroups = joinedGroups + extraGroups.mapNotNull { group -> group.id?.let { it to group } }

        val personalVotes = myRatings.mapNotNull { rating ->
            val subject = allSubjects[rating.subjectInstanceId] ?: return@mapNotNull null
            val groupId = subject.groupId ?: return@mapNotNull null
            val group = allGroups[groupId] ?: return@mapNotNull null
            val config = group.scoring
            PersonalVote(
                subject = subject,
                groupName = group.name,
                rating = rating,
                total = ScoreEngine.totalScore(rating, config),
                maxTotal = config.maxTotal,
                isInJoinedGroup = joinedGroups.containsKey(groupId)
            )
        }.sortedByDescending { if (it.maxTotal > 0.0) it.total / it.maxTotal else 0.0 }

        Snapshot(boards, personalVotes)
    }

    private fun buildBoard(
        group: FriendGroup,
        allSubjects: List<SubjectInstance>,
        allRatings: List<Rating>,
        allMemberships: List<GroupMembership>,
        deviceId: String
    ): GroupBoard {
        val subjects = allSubjects.filter { it.groupId == group.id }
        val subjectIds = subjects.mapNotNull { it.id }.toSet()
        val ratings = allRatings.filter { it.subjectInstanceId in subjectIds }
        val ratingsBySubject = ratings
            .groupBy { it.subjectInstanceId }
            .mapValues { (_, list) -> list.sortedByDescending { it.updatedAt.orEmpty() } }
        val memberships = allMemberships.filter { it.groupId == group.id }
        val votedByMe = ratings.filter { it.deviceId == deviceId }.map { it.subjectInstanceId }.toSet()
        return GroupBoard(
            group = group,
            entries = ScoreEngine.rank(subjects, ratingsBySubject, group.scoring),
            ratingsBySubject = ratingsBySubject,
            members = MemberResolver.resolve(group, memberships, ratings),
            pending = subjects
                .filter { subject ->
                    val id = subject.id
                    id != null && id !in votedByMe
                }
                .sortedByDescending { it.createdAt.orEmpty() },
            myMembership = memberships.firstOrNull { it.deviceId == deviceId },
            totalVotes = ratings.size
        )
    }

    // ---------------------------------------------------------------------------------------
    // Realtime
    // ---------------------------------------------------------------------------------------

    /**
     * Sottoscrive le modifiche PostgreSQL dello schema `public` (gruppi, soggetti, voti, membri)
     * e chiede un nuovo caricamento a ogni evento. Il canale viene sempre chiuso e rimosso.
     */
    private fun startRealtime() {
        if (realtimeJob?.isActive == true || !SupabaseClientProvider.isConfigured) return
        realtimeJob = viewModelScope.launch {
            val client = SupabaseClientProvider.requireClient()
            val channel = client.channel("poorks-${UUID.randomUUID().toString().take(8)}")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public")
                val collector = launch { changes.collect { refresh() } }
                channel.subscribe(blockUntilSubscribed = true)
                mutableState.update { it.copy(realtimeError = null) }
                collector.join()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                mutableState.update {
                    it.copy(realtimeError = "Aggiornamenti in tempo reale non disponibili: usa ↻ per aggiornare.")
                }
            } finally {
                withContext(NonCancellable) {
                    runCatching { channel.unsubscribe() }
                    runCatching { client.realtime.removeChannel(channel) }
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------
    // Supporto
    // ---------------------------------------------------------------------------------------

    /**
     * Esegue un'operazione utente: blocca i doppi invii, espone l'esito in [RanklyUiState.outcome]
     * e in caso di successo richiede un nuovo caricamento. Se l'accesso non è più valido
     * (logout da un altro dispositivo o password cambiata) torna alla schermata di accesso.
     */
    private fun runAction(action: UserAction, block: suspend () -> String) {
        if (mutableState.value.runningAction != null) return
        mutableState.update { it.copy(runningAction = action, outcome = null) }
        viewModelScope.launch {
            val outcome = try {
                OperationOutcome.Success(action, block())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (expired: SessionExpiredException) {
                signOutLocally()
                OperationOutcome.Failure(action, SESSION_EXPIRED_MESSAGE)
            } catch (exception: Exception) {
                OperationOutcome.Failure(action, exception.toUserMessage("Operazione non riuscita."))
            }
            mutableState.update { it.copy(runningAction = null, outcome = outcome) }
            if (outcome is OperationOutcome.Success) refresh()
        }
    }

    private suspend fun saveRating(subjectId: String, group: FriendGroup, input: RatingInput) {
        val config = group.scoring
        val scores = input.scores.map { ScoreEngine.snap(it, config.scoreStep, config.scoreMax) }
        ScoreEngine.validateRating(scores, input.awardedBonuses, config)?.let { throw UserFacingException(it) }
        val nickname = preferences.nicknameFlow.first().trim().take(GroupRules.MAX_NICKNAME_LENGTH)
        ratingRepository.upsertRating(
            RatingUpsert(
                subjectInstanceId = subjectId,
                deviceId = authenticatedDeviceId(),
                // Anonimato: per i voti anonimi il nickname non viene mai salvato.
                authorNickname = if (input.anonymous) null else nickname.ifBlank { null },
                isAnonymous = input.anonymous,
                scores = scores,
                awardedBonuses = input.awardedBonuses.filter { it in config.bonuses.indices }.sorted(),
                note = if (group.commentsEnabled) {
                    input.note.trim().take(GroupRules.MAX_NOTE_LENGTH).ifBlank { null }
                } else {
                    null
                },
                updatedAt = Instant.now().toString()
            )
        )
    }

    private fun validateInput(input: RatingInput, group: FriendGroup) {
        val config = group.scoring
        val scores = input.scores.map { ScoreEngine.snap(it, config.scoreStep, config.scoreMax) }
        ScoreEngine.validateRating(scores, input.awardedBonuses, config)?.let { throw UserFacingException(it) }
    }

    private fun requireGroup(groupId: String): FriendGroup =
        mutableState.value.groups.firstOrNull { it.id == groupId }
            ?: throw UserFacingException("Gruppo non trovato: aggiorna e riprova.")

    private suspend fun requireAdmin(group: FriendGroup, message: String): String {
        val deviceId = authenticatedDeviceId()
        if (!group.isAdmin(deviceId)) throw UserFacingException(message)
        return deviceId
    }

    private suspend fun rememberJoinedGroup(group: FriendGroup) {
        preferences.addGroupCode(group.inviteCode)
        preferences.setSelectedGroupCode(group.inviteCode)
        mutableState.update { state ->
            state.copy(
                savedGroupCodes = (state.savedGroupCodes + group.inviteCode).distinct(),
                selectedGroupCode = group.inviteCode,
                groups = if (state.groups.any { it.id == group.id }) state.groups else state.groups + group
            )
        }
    }

    private fun membershipPayload(groupId: String, deviceId: String, anonymous: Boolean): MembershipUpsert {
        val state = mutableState.value
        return MembershipUpsert(
            groupId = groupId,
            deviceId = deviceId,
            nickname = if (anonymous) null else state.nickname.trim().take(GroupRules.MAX_NICKNAME_LENGTH).ifBlank { null },
            avatarData = if (anonymous) null else state.avatar.takeIf { it.startsWith("data:") },
            isAnonymous = anonymous,
            updatedAt = Instant.now().toString()
        )
    }

    /**
     * Verifica che la sessione Supabase sia ancora collegata all'account salvato sul dispositivo
     * e restituisce il profilo aggiornato (nickname e avatar possono cambiare da un altro dispositivo).
     * @throws SessionExpiredException se l'accesso non è più valido.
     */
    private suspend fun requireAccount(): AccountProfile {
        val savedUserId = preferences.getAccountUserId() ?: throw SessionExpiredException()
        when (SupabaseClientProvider.storedSession()) {
            StoredSession.PRESENT -> Unit
            StoredSession.UNREACHABLE -> throw IOException("Supabase non raggiungibile.")
            StoredSession.ABSENT -> throw SessionExpiredException()
        }
        val account = accountRepository.currentAccount() ?: throw SessionExpiredException()
        if (account.userId != savedUserId) throw SessionExpiredException()
        return account
    }

    /** ID dell'account verificato: è il valore delle colonne `device_id` su Supabase. */
    private suspend fun authenticatedDeviceId(): String = requireAccount().userId

    /** Allinea nickname e avatar locali a quelli dell'account (fonte di verità su Supabase). */
    private suspend fun applyAccountProfile(account: AccountProfile) {
        val avatar = account.avatarData.orEmpty()
        val state = mutableState.value
        if (state.nickname == account.nickname && state.avatar == avatar) return
        preferences.setNickname(account.nickname)
        preferences.setAvatarUri(avatar)
        mutableState.update { it.copy(nickname = account.nickname, avatar = avatar) }
    }

    private fun isSignedInAs(deviceId: String): Boolean {
        val state = mutableState.value
        return state.authStatus == AuthStatus.SIGNED_IN && state.deviceId == deviceId
    }

    /** Codice invito leggibile (niente 0/O/1/I) con riprova in caso di collisione sul vincolo UNIQUE. */
    private suspend fun insertGroupWithUniqueCode(build: (String) -> GroupInsert): FriendGroup {
        var lastError: Exception? = null
        repeat(3) {
            try {
                return groupRepository.create(build(newInviteCode()))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                val message = exception.message.orEmpty()
                if (!message.contains("duplicate", ignoreCase = true) && !message.contains("23505")) throw exception
                lastError = exception
            }
        }
        throw lastError ?: IllegalStateException("Impossibile generare un codice invito univoco.")
    }

    private fun newInviteCode(): String {
        val suffix = (1..6).map { INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)] }.joinToString("")
        return "POORK-$suffix"
    }

    /** Esegue [block] ignorando gli errori (operazioni accessorie), senza intercettare la cancellazione. */
    private inline fun <T> bestEffort(block: () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        null
    }

    private companion object {
        const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}

/** Errore di validazione con messaggio già pronto per l'utente. */
private class UserFacingException(message: String) : Exception(message)

private const val SESSION_EXPIRED_MESSAGE = "La sessione è scaduta: accedi di nuovo."

/** La sessione non è più collegata all'account (logout da un altro dispositivo o password cambiata). */
private class SessionExpiredException : Exception(SESSION_EXPIRED_MESSAGE)

private val SCHEMA_ERROR_HINTS =
    listOf("schema cache", "does not exist", "pgrst200", "pgrst202", "pgrst204", "42703", "42p01")
private val DATABASE_PERMISSION_ERROR_HINTS = listOf("42501", "permission denied")
private val ANONYMOUS_AUTH_ERROR_HINTS = listOf("anonymous sign-ins are disabled", "anonymous sign-in is disabled")

/** Converte un'eccezione in un messaggio breve e comprensibile. */
internal fun Throwable.toUserMessage(fallback: String): String {
    if (this is UserFacingException) return message ?: fallback
    val chain = generateSequence(this) { it.cause }.toList()
    if (chain.any { it is IOException || it.javaClass.simpleName == "HttpRequestException" }) {
        return "Connessione non disponibile. Controlla la rete e riprova."
    }
    val details = chain.mapNotNull { it.message }.joinToString(" ")
    if (ANONYMOUS_AUTH_ERROR_HINTS.any { details.contains(it, ignoreCase = true) }) {
        return "Login anonimo disabilitato: abilita \"Anonymous Sign-ins\" in Supabase Dashboard > Authentication > Providers."
    }
    if (DATABASE_PERMISSION_ERROR_HINTS.any { details.contains(it, ignoreCase = true) }) {
        return "Permessi Supabase non configurati: esegui lo script supabase/schema.sql."
    }
    val mentionsMissingScoringColumn =
        listOf("awarded_bonuses", "score_max").any { details.contains(it, ignoreCase = true) } &&
            details.contains("column", ignoreCase = true) &&
            (details.contains("missing", ignoreCase = true) ||
                details.contains("not found", ignoreCase = true) ||
                details.contains("does not exist", ignoreCase = true))
    if (SCHEMA_ERROR_HINTS.any { details.contains(it, ignoreCase = true) } || mentionsMissingScoringColumn) {
        val diagnostic = chain.mapNotNull { it.message }
            .firstOrNull { message ->
                SCHEMA_ERROR_HINTS.any { message.contains(it, ignoreCase = true) } ||
                    (mentionsMissingScoringColumn && message.contains("column", ignoreCase = true))
            }
            ?.replace(Regex("\\s+"), " ")
            ?.take(180)
        val nextStep =
            "Schema Supabase non disponibile: verifica che l'app usi il progetto in cui hai eseguito supabase/schema.sql e che la cache PostgREST sia aggiornata."
        return diagnostic?.let { "$nextStep Dettaglio: $it" } ?: nextStep
    }
    return message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()?.take(160) ?: fallback
}

private fun GroupDraft.normalized(): GroupDraft = copy(
    name = name.trim(),
    logo = logo?.takeIf { it.isNotBlank() },
    categories = categories.map { it.trim() },
    bonuses = bonuses.map { it.copy(name = it.name.trim()) }
)
