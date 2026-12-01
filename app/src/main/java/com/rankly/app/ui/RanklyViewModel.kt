package com.rankly.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rankly.app.data.local.UserPreferencesManager
import com.rankly.app.data.remote.GroupRepository
import com.rankly.app.data.remote.RatingRepository
import com.rankly.app.data.remote.SupabaseClientProvider
import com.rankly.app.domain.model.FriendGroup
import com.rankly.app.domain.model.GroupLeaderboardEntry
import com.rankly.app.domain.model.Rating
import com.rankly.app.domain.model.SubjectInstance
import com.rankly.app.domain.model.SubjectType
import com.rankly.app.domain.model.SubjectWithRating
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

data class SubjectDetailData(
    val subject: SubjectInstance,
    val ratings: List<Rating>
)

data class RanklyUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val deviceId: String = "",
    val nickname: String = "",
    val personalRatings: List<SubjectWithRating> = emptyList(),
    val groups: List<FriendGroup> = emptyList(),
    val leaderboards: Map<String, List<GroupLeaderboardEntry>> = emptyMap(),
    val detail: SubjectDetailData? = null,
    val error: String? = null,
    val notice: String? = null
)

class RanklyViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = UserPreferencesManager(application)
    private val groupsRepository = GroupRepository()
    private val ratingsRepository = RatingRepository()
    private val mutableState = MutableStateFlow(RanklyUiState())
    private var realtimeJob: Job? = null
    val uiState: StateFlow<RanklyUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isLoading = true, error = null)
            try {
                val deviceId = preferences.getOrCreateDeviceId()
                val nickname = preferences.nicknameFlow.first()
                if (!SupabaseClientProvider.isConfigured) {
                    mutableState.value = mutableState.value.copy(
                        isLoading = false,
                        deviceId = deviceId,
                        nickname = nickname,
                        error = "Supabase non configurato. Inserisci SUPABASE_URL e SUPABASE_ANON_KEY in local.properties."
                    )
                    return@launch
                }

                val savedCodes = preferences.joinedGroupCodesFlow.first()
                val groups = savedCodes.mapNotNull { groupsRepository.findByInviteCode(it) }
                val boards = groups.mapNotNull { group ->
                    group.id?.let { id -> id to ratingsRepository.groupLeaderboard(id) }
                }.toMap()
                val personal = ratingsRepository.personalRatings(deviceId)
                val openDetail = mutableState.value.detail
                val refreshedDetail = openDetail?.let { detail ->
                    detail.subject.id?.let { id ->
                        detail.copy(ratings = ratingsRepository.ratingsForSubject(id))
                    } ?: detail
                }
                mutableState.value = RanklyUiState(
                    isLoading = false,
                    deviceId = deviceId,
                    nickname = nickname,
                    personalRatings = personal,
                    groups = groups,
                    leaderboards = boards,
                    detail = refreshedDetail,
                    notice = mutableState.value.notice
                )
                startRealtimeUpdates(deviceId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    deviceId = preferences.getOrCreateDeviceId(),
                    error = exception.message ?: "Impossibile caricare i dati."
                )
            }
        }
    }

    fun saveNickname(nickname: String) {
        viewModelScope.launch {
            val safeNickname = nickname.trim().take(50)
            preferences.setNickname(safeNickname)
            mutableState.value = mutableState.value.copy(nickname = safeNickname, notice = "Nickname salvato.")
        }
    }

    fun joinGroup(inviteCode: String) = runSubmission {
        val group = groupsRepository.findByInviteCode(inviteCode)
            ?: error("Nessun gruppo trovato con questo codice.")
        preferences.addGroupCode(group.inviteCode)
        "Sei entrato nel gruppo ${group.name}."
    }

    fun createGroup(name: String) = runSubmission {
        require(name.isNotBlank()) { "Inserisci il nome del gruppo." }
        require(name.trim().length <= 80) { "Il nome del gruppo non può superare 80 caratteri." }
        val code = "RANK-${UUID.randomUUID().toString().take(6).uppercase()}"
        val group = groupsRepository.create(name.trim(), code, requireDeviceId())
        preferences.addGroupCode(group.inviteCode)
        "Gruppo creato. Codice invito: ${group.inviteCode}"
    }

    fun submitNewSubject(
        name: String,
        type: SubjectType,
        cat1Label: String,
        cat2Label: String,
        bonusLabel: String,
        group: FriendGroup?,
        cat1: Double,
        cat2: Double,
        hasBonus: Boolean,
        anonymous: Boolean,
        note: String
    ) = runSubmission {
        validateSubject(name, cat1Label, cat2Label, bonusLabel)
        val subject = ratingsRepository.createSubject(
            name.trim(), type, cat1Label.trim(), cat2Label.trim(), bonusLabel.trim(),
            group, requireDeviceId()
        )
        submitRating(subject, cat1, cat2, hasBonus, anonymous, note)
        "Voto salvato."
    }

    fun submitContribution(
        subject: SubjectInstance,
        cat1: Double,
        cat2: Double,
        hasBonus: Boolean,
        anonymous: Boolean,
        note: String
    ) = runSubmission {
        submitRating(subject, cat1, cat2, hasBonus, anonymous, note)
        "Voto aggiornato."
    }

    fun openDetail(subject: SubjectInstance) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isLoading = true, error = null)
            try {
                val id = subject.id ?: error("Identificativo soggetto mancante.")
                val ratings = ratingsRepository.ratingsForSubject(id)
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    detail = SubjectDetailData(subject, ratings)
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Impossibile caricare il dettaglio."
                )
            }
        }
    }

    fun closeDetail() {
        mutableState.value = mutableState.value.copy(detail = null, error = null)
    }

    private suspend fun submitRating(
        subject: SubjectInstance,
        cat1: Double,
        cat2: Double,
        hasBonus: Boolean,
        anonymous: Boolean,
        note: String
    ) {
        ratingsRepository.upsertRating(
            subjectId = subject.id ?: error("Identificativo soggetto mancante."),
            deviceId = requireDeviceId(),
            nickname = preferences.nicknameFlow.first(),
            anonymous = anonymous,
            cat1Score = cat1,
            cat2Score = cat2,
            hasBonus = hasBonus,
            note = note
        )
    }

    private suspend fun requireDeviceId(): String = preferences.getOrCreateDeviceId()

    private fun validateSubject(name: String, cat1: String, cat2: String, bonus: String) {
        require(name.isNotBlank()) { "Inserisci il nome del soggetto." }
        require(cat1.isNotBlank() && cat2.isNotBlank() && bonus.isNotBlank()) {
            "Completa tutte le etichette di valutazione."
        }
        require(name.length <= 120 && cat1.length <= 50 && cat2.length <= 50 && bonus.length <= 50) {
            "Il nome o un'etichetta supera la lunghezza consentita."
        }
    }

    private fun runSubmission(block: suspend () -> String) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isSubmitting = true, error = null, notice = null)
            try {
                val notice = block()
                mutableState.value = mutableState.value.copy(isSubmitting = false, notice = notice)
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isSubmitting = false,
                    error = exception.message ?: "Operazione non riuscita."
                )
            }
        }
    }

    private fun startRealtimeUpdates(deviceId: String) {
        if (realtimeJob?.isActive == true || !SupabaseClientProvider.isConfigured) return
        realtimeJob = viewModelScope.launch {
            val channel = SupabaseClientProvider.requireClient().channel("rankly-${deviceId.take(8)}")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public")
                val changeCollector = launch {
                    changes.collect {
                        refresh()
                    }
                }
                channel.subscribe(blockUntilSubscribed = true)
                changeCollector.join()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = "Aggiornamenti in tempo reale non disponibili: ${exception.message ?: "errore di connessione"}. Puoi aggiornare manualmente."
                )
            } finally {
                channel.unsubscribe()
            }
        }
    }
}
