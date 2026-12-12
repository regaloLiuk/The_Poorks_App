package com.rankly.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rankly.app.data.local.UserPreferencesManager
import com.rankly.app.data.remote.DeviceIdentityRepository
import com.rankly.app.data.remote.GroupRepository
import com.rankly.app.data.remote.RatingRepository
import com.rankly.app.data.remote.SupabaseClientProvider
import com.rankly.app.domain.DeviceRecoveryCode
import com.rankly.app.domain.GroupRules
import com.rankly.app.domain.MemberResolver
import com.rankly.app.domain.ScoreEngine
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
import kotlinx.coroutines.awaitAll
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
    CREATE_GROUP,
    JOIN_GROUP,
    UPDATE_GROUP,
    LEAVE_GROUP,
    CREATE_SUBJECT,
    SUBMIT_RATING,
    DELETE_SUBJECT,
    CREATE_RECOVERY_CODE,
    RESTORE_DEVICE,
    UPDATE_PROFILE,
    UPDATE_MEMBERSHIP
}

sealed interface OperationOutcome {
    val action: UserAction
    val message: String

    data class Success(override val action: UserAction, override val message: String) : OperationOutcome
    data class Failure(override val action: UserAction, override val message: String) : OperationOutcome
}

/**
 * Stato unico e immutabile dell'app (MVVM unidirezionale).
 *
 * - Loading: [isInitialLoading] durante il primo caricamento, [isRefreshing] per gli aggiornamenti
 *   in background (non sostituiscono mai la schermata corrente).
 * - Error: [loadError] per il caricamento, [OperationOutcome.Failure] per le operazioni.
 * - Success: [groups], [boards] e [personalVotes].
 */
data class RanklyUiState(
    val isConfigured: Boolean = true,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val loadError: String? = null,
    val realtimeError: String? = null,
    val runningAction: UserAction? = null,
    val outcome: OperationOutcome? = null,
    val recoveryCode: String? = null,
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

    /** Primo avvio: nessun gruppo salvato sul dispositivo (non dipende dall'esito della rete). */
    val needsOnboarding: Boolean
        get() = isConfigured && !isInitialLoading && savedGroupCodes.isEmpty()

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
    private val identityRepository = DeviceIdentityRepository()
    private val random = SecureRandom()

    private val mutableState = MutableStateFlow(RanklyUiState())
    val uiState: StateFlow<RanklyUiState> = mutableState.asStateFlow()

    // Le richieste di ricarica sono servite in sequenza; CONFLATED accorpa le raffiche
    // (es. molti eventi Realtime) in un solo caricamento, senza sovrapposizioni.
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var realtimeJob: Job? = null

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

    fun consumeRecoveryCode() {
        mutableState.update { it.copy(recoveryCode = null) }
    }

    // ---------------------------------------------------------------------------------------
    // Gruppi
    // ---------------------------------------------------------------------------------------

    /** Crea un gruppo: chi lo crea ne diventa Amministratore (`created_by_device_id`). */
    fun createGroup(draft: GroupDraft, nickname: String) = runAction(UserAction.CREATE_GROUP) {
        GroupRules.validate(draft)?.let { throw UserFacingException(it) }
        val deviceId = authenticatedDeviceId()
        saveNicknameIfProvided(nickname)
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
        rememberJoinedGroup(group)
        group.id?.let { id -> bestEffort { groupRepository.upsertMember(membershipPayload(id, deviceId, anonymous = false)) } }
        "Gruppo creato! Codice invito: ${group.inviteCode}"
    }

    /** Ingresso tramite codice invito come Valutatore, con nickname oppure in forma anonima. */
    fun joinGroup(inviteCode: String, nickname: String, anonymous: Boolean) = runAction(UserAction.JOIN_GROUP) {
        val code = inviteCode.trim().uppercase()
        if (code.isEmpty()) throw UserFacingException("Inserisci il codice invito.")
        if (!anonymous) saveNicknameIfProvided(nickname)
        val deviceId = authenticatedDeviceId()
        val nicknameForGroup = if (anonymous) null else nickname.trim().take(GroupRules.MAX_NICKNAME_LENGTH).ifBlank { null }
        val avatarForGroup = if (anonymous) null else preferences.avatarUriFlow.first().takeIf { it.startsWith("data:") }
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

    /** Rimuove il gruppo dalla lista locale e la partecipazione dalla barra membri. */
    fun leaveGroup(groupId: String) = runAction(UserAction.LEAVE_GROUP) {
        val group = requireGroup(groupId)
        val deviceId = authenticatedDeviceId()
        preferences.removeGroupCode(group.inviteCode)
        bestEffort { groupRepository.removeMember(groupId, deviceId) }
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

    fun saveNickname(nickname: String) = runAction(UserAction.UPDATE_PROFILE) {
        val clean = nickname.trim()
        if (clean.length > GroupRules.MAX_NICKNAME_LENGTH) {
            throw UserFacingException("Il nickname può avere al massimo ${GroupRules.MAX_NICKNAME_LENGTH} caratteri.")
        }
        preferences.setNickname(clean)
        mutableState.update { it.copy(nickname = clean) }
        if (syncProfileToGroups()) {
            "Nickname salvato."
        } else {
            "Nickname salvato sul dispositivo, ma non in tutti i gruppi: riprova più tardi."
        }
    }

    /** [dataUri] è la miniatura prodotta da `ImageCodec`: resta valida anche dopo il riavvio. */
    fun saveAvatar(dataUri: String) = runAction(UserAction.UPDATE_PROFILE) {
        preferences.setAvatarUri(dataUri)
        mutableState.update { it.copy(avatar = dataUri) }
        if (syncProfileToGroups()) {
            "Avatar aggiornato."
        } else {
            "Avatar salvato sul dispositivo, ma non in tutti i gruppi: riprova più tardi."
        }
    }

    fun createRecoveryCode() = runAction(UserAction.CREATE_RECOVERY_CODE) {
        authenticatedDeviceId()
        val code = DeviceRecoveryCode.generate()
        identityRepository.registerRecoveryCode(
            checkNotNull(DeviceRecoveryCode.hash(code)) { "Impossibile generare il codice di recupero." }
        )
        mutableState.update { it.copy(recoveryCode = code) }
        "Codice di recupero generato. Salvalo: non verrà conservato nell'app."
    }

    fun restoreDevice(code: String) = runAction(UserAction.RESTORE_DEVICE) {
        val codeHash = DeviceRecoveryCode.hash(code)
            ?: throw UserFacingException("Il codice di recupero non è valido.")
        SupabaseClientProvider.requireAuthenticatedDeviceId(allowAnonymousSignIn = true)
        val deviceId = try {
            identityRepository.restoreDeviceIdentity(codeHash)
        } catch (exception: Exception) {
            val details = generateSequence<Throwable>(exception) { it.cause }
                .mapNotNull { it.message }
                .joinToString(" ")
            if (details.contains("Codice di recupero non valido o già utilizzato", ignoreCase = true)) {
                throw UserFacingException("Codice di recupero non valido o già utilizzato. Controlla il codice e riprova.")
            }
            throw exception
        }
        preferences.setDeviceId(deviceId)

        val groups = groupRepository.groupsForDevice(deviceId)
        val inviteCodes = groups.mapNotNull { it.inviteCode }.distinct()
        preferences.replaceGroupCodes(inviteCodes)
        val selectedCode = inviteCodes.firstOrNull()
        if (selectedCode != null) {
            preferences.setSelectedGroupCode(selectedCode)
        } else {
            preferences.clearSelectedGroupCode()
        }
        mutableState.update {
            it.copy(
                deviceId = deviceId,
                savedGroupCodes = inviteCodes,
                selectedGroupCode = selectedCode,
                groups = groups,
                boards = emptyMap(),
                personalVotes = emptyList()
            )
        }

        val replacementCode = DeviceRecoveryCode.generate()
        identityRepository.registerRecoveryCode(
            checkNotNull(DeviceRecoveryCode.hash(replacementCode))
        )
        mutableState.update { it.copy(recoveryCode = replacementCode) }
        "Dispositivo ripristinato. Salva il nuovo codice di recupero."
    }

    // ---------------------------------------------------------------------------------------
    // Caricamento dati
    // ---------------------------------------------------------------------------------------

    private suspend fun bootstrap() {
        try {
            val configured = SupabaseClientProvider.isConfigured
            val deviceId = if (configured) authenticatedDeviceId() else preferences.getDeviceId().orEmpty()
            val nickname = preferences.nicknameFlow.first()
            val avatar = preferences.avatarUriFlow.first()
            val codes = preferences.joinedGroupCodesFlow.first().toList()
            val selected = preferences.selectedGroupCodeFlow.first()
            mutableState.update {
                it.copy(
                    isConfigured = configured,
                    isInitialLoading = configured,
                    deviceId = deviceId,
                    nickname = nickname,
                    avatar = avatar,
                    savedGroupCodes = codes,
                    selectedGroupCode = selected
                )
            }
            if (configured) refreshRequests.trySend(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            mutableState.update {
                it.copy(isInitialLoading = false, loadError = exception.toUserMessage("Impossibile leggere i dati locali."))
            }
        }
    }

    private suspend fun loadData() {
        mutableState.update { it.copy(isRefreshing = true) }
        try {
            val deviceId = authenticatedDeviceId()
            val requestedCodes = preferences.joinedGroupCodesFlow.first()
            val snapshot = loadSnapshot(deviceId, requestedCodes)
            snapshot.missingCodes.forEach { preferences.removeGroupCode(it) }

            // Rilegge i codici: un gruppo creato o lasciato durante il caricamento non deve
            // ricomparire o sparire in modo temporaneo.
            val latestCodes = preferences.joinedGroupCodesFlow.first()
            val groups = snapshot.groups.filter { it.inviteCode in latestCodes }
            val boards = snapshot.boards.filterValues { it.group.inviteCode in latestCodes }
            val codes = latestCodes.filterNot { it in snapshot.missingCodes }

            mutableState.update { state ->
                val selected = state.selectedGroupCode?.takeIf { it in codes }
                    ?: groups.firstOrNull()?.inviteCode
                state.copy(
                    isInitialLoading = false,
                    isRefreshing = false,
                    hasLoadedOnce = true,
                    loadError = null,
                    deviceId = deviceId,
                    savedGroupCodes = codes,
                    selectedGroupCode = selected,
                    groups = groups,
                    boards = boards,
                    personalVotes = snapshot.personalVotes
                )
            }
            healMemberships(deviceId, boards.values)
            startRealtime()
        } catch (cancelled: CancellationException) {
            throw cancelled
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
        val groups: List<FriendGroup>,
        val boards: Map<String, GroupBoard>,
        val personalVotes: List<PersonalVote>,
        val missingCodes: Set<String>
    )

    /** Carica in parallelo gruppi, soggetti, voti e membri con query filtrate per gruppo/dispositivo. */
    private suspend fun loadSnapshot(deviceId: String, codes: Set<String>): Snapshot = coroutineScope {
        val lookups = codes.map { code -> async { code to groupRepository.findByInviteCode(code) } }.awaitAll()
        val groups = lookups.mapNotNull { it.second }.filter { it.id != null }.distinctBy { it.id }
        val missingCodes = lookups.filter { it.second == null }.map { it.first }.toSet()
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

        Snapshot(groups, boards, personalVotes, missingCodes)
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

    /**
     * Registra in `group_members` i dispositivi entrati prima della tabella membri.
     * Se tutti i voti esistenti dell'utente nel gruppo sono anonimi, resta anonimo.
     */
    private suspend fun healMemberships(deviceId: String, boards: Collection<GroupBoard>) {
        boards.filter { it.myMembership == null && it.groupId.isNotBlank() }.forEach { board ->
            val myRatings = board.ratingsBySubject.values.flatten().filter { it.deviceId == deviceId }
            val anonymous = myRatings.isNotEmpty() && myRatings.all { it.isAnonymous }
            bestEffort { groupRepository.upsertMember(membershipPayload(board.groupId, deviceId, anonymous)) }
        }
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
     * e in caso di successo richiede un nuovo caricamento.
     */
    private fun runAction(action: UserAction, block: suspend () -> String) {
        if (mutableState.value.runningAction != null) return
        mutableState.update { it.copy(runningAction = action, outcome = null) }
        viewModelScope.launch {
            val outcome = try {
                OperationOutcome.Success(action, block())
            } catch (cancelled: CancellationException) {
                throw cancelled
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

    private suspend fun saveNicknameIfProvided(nickname: String) {
        val clean = nickname.trim().take(GroupRules.MAX_NICKNAME_LENGTH)
        if (clean.isEmpty()) return
        preferences.setNickname(clean)
        mutableState.update { it.copy(nickname = clean) }
    }

    /** Aggiorna nickname e avatar in tutti i gruppi in cui l'utente non partecipa in forma anonima. */
    private suspend fun syncProfileToGroups(): Boolean {
        val deviceId = authenticatedDeviceId()
        var allSynced = true
        mutableState.value.boards.values
            .filter { it.myMembership?.isAnonymous == false }
            .forEach { board ->
                val synced = bestEffort {
                    groupRepository.upsertMember(membershipPayload(board.groupId, deviceId, anonymous = false))
                } != null
                if (!synced) allSynced = false
            }
        return allSynced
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

    /** Verifica l'identità Supabase salvata; la registra solo al primo accesso del dispositivo. */
    private suspend fun authenticatedDeviceId(): String {
        val savedDeviceId = preferences.getDeviceId()
        SupabaseClientProvider.requireAuthenticatedDeviceId(
            allowAnonymousSignIn = savedDeviceId == null
        )
        val authenticatedId = identityRepository.currentDeviceId()
        val deviceId = requireSameDeviceIdentity(savedDeviceId, authenticatedId)
        if (savedDeviceId == null) preferences.setDeviceId(deviceId)
        return deviceId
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

internal fun requireSameDeviceIdentity(savedDeviceId: String?, authenticatedDeviceId: String): String {
    if (savedDeviceId != null && savedDeviceId != authenticatedDeviceId) {
        throw IllegalStateException(
            "L'identità Supabase attiva non coincide con quella salvata sul dispositivo. " +
                "Accesso bloccato per evitare una nuova identità."
        )
    }
    return authenticatedDeviceId
}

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
