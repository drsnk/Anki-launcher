package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnkiFlashcard
import com.example.data.DockSide
import com.example.data.LauncherProfile
import com.example.data.NeuAnkiRepository
import com.example.data.ReviewRating
import com.example.data.UiState
import com.example.ui.theme.NeuThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PomodoroPhase(val shortLabel: String, val fullLabel: String, val defaultMinutes: Int) {
    FOCUS("FOCUS", "25m Focus", 25),
    SHORT_BREAK("BREAK", "5m Short Break", 5),
    LONG_BREAK("REST", "15m Long Break", 15),
    DEEP_WORK("DEEP", "50m Deep Study", 50)
}

data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val completedFocusSessions: Int = 0
) {
    val progressFraction: Float
        get() = if (totalSeconds > 0) {
            (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val formattedTime: String
        get() {
            val mins = (remainingSeconds / 60).coerceAtLeast(0)
            val secs = (remainingSeconds % 60).coerceAtLeast(0)
            return "%02d:%02d".format(mins, secs)
        }
}

class LauncherViewModel(
    private val repository: NeuAnkiRepository
) : ViewModel() {

    private val _selectedDeck = MutableStateFlow(ALL_DECKS)
    val selectedDeck: StateFlow<String> = _selectedDeck.asStateFlow()

    private val _isCardFlipped = MutableStateFlow(false)
    val isCardFlipped: StateFlow<Boolean> = _isCardFlipped.asStateFlow()

    private val _showHint = MutableStateFlow(false)
    val showHint: StateFlow<Boolean> = _showHint.asStateFlow()

    private val _studyAheadMode = MutableStateFlow(false)
    val studyAheadMode: StateFlow<Boolean> = _studyAheadMode.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _pomodoroState = MutableStateFlow(PomodoroState())
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()

    private var pomodoroTickerJob: Job? = null

    val profileState: StateFlow<UiState<LauncherProfile>> = repository.observeProfile()
        .map<LauncherProfile?, UiState<LauncherProfile>> { profile ->
            UiState.Success(profile ?: LauncherProfile())
        }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing launcher profile", error)
            emit(UiState.Error(error.message ?: "Failed to load launcher profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val flashcardsState: StateFlow<UiState<List<AnkiFlashcard>>> = repository.observeFlashcards()
        .map<List<AnkiFlashcard>, UiState<List<AnkiFlashcard>>> { cards ->
            UiState.Success(cards.sortedBy { it.dueEpochMillis })
        }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing Anki flashcards", error)
            emit(UiState.Error(error.message ?: "Failed to load Anki flashcards"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized()
            repository.seedStarterDecksIfEmpty()
        }
    }

    fun togglePomodoroRunning() {
        val current = _pomodoroState.value
        if (current.isRunning) {
            pausePomodoro()
        } else {
            startPomodoro()
        }
    }

    private fun startPomodoro() {
        val current = _pomodoroState.value
        val startRemaining = if (current.remainingSeconds <= 0) current.totalSeconds else current.remainingSeconds
        _pomodoroState.value = current.copy(remainingSeconds = startRemaining, isRunning = true)
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = viewModelScope.launch {
            while (_pomodoroState.value.isRunning) {
                delay(1000L)
                val state = _pomodoroState.value
                if (!state.isRunning) break
                val nextRem = state.remainingSeconds - 1
                if (nextRem > 0) {
                    _pomodoroState.value = state.copy(remainingSeconds = nextRem)
                } else {
                    handlePomodoroPhaseCompleted(state)
                    break
                }
            }
        }
    }

    private fun pausePomodoro() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
        _pomodoroState.value = _pomodoroState.value.copy(isRunning = false)
    }

    fun resetPomodoro() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
        val current = _pomodoroState.value
        val defaultSecs = current.phase.defaultMinutes * 60
        _pomodoroState.value = current.copy(
            totalSeconds = defaultSecs,
            remainingSeconds = defaultSecs,
            isRunning = false
        )
    }

    fun selectPomodoroPhase(phase: PomodoroPhase, autoStart: Boolean = false) {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
        val secs = phase.defaultMinutes * 60
        _pomodoroState.value = _pomodoroState.copyWithPhase(phase, secs)
        if (autoStart) {
            startPomodoro()
        }
    }

    private fun MutableStateFlow<PomodoroState>.copyWithPhase(
        phase: PomodoroPhase,
        secs: Int
    ): PomodoroState = value.copy(
        phase = phase,
        totalSeconds = secs,
        remainingSeconds = secs,
        isRunning = false
    )

    fun addPomodoroMinutes(extraMinutes: Int) {
        val current = _pomodoroState.value
        val extraSecs = extraMinutes * 60
        val newRemaining = (current.remainingSeconds + extraSecs).coerceIn(60, 120 * 60)
        val newTotal = maxOf(current.totalSeconds, newRemaining)
        _pomodoroState.value = current.copy(
            totalSeconds = newTotal,
            remainingSeconds = newRemaining
        )
    }

    private fun handlePomodoroPhaseCompleted(finishedState: PomodoroState) {
        val wasFocus = finishedState.phase == PomodoroPhase.FOCUS ||
            finishedState.phase == PomodoroPhase.DEEP_WORK
        val newCount = if (wasFocus) {
            finishedState.completedFocusSessions + 1
        } else {
            finishedState.completedFocusSessions
        }
        val nextPhase = when {
            wasFocus && newCount % 4 == 0 -> PomodoroPhase.LONG_BREAK
            wasFocus -> PomodoroPhase.SHORT_BREAK
            else -> PomodoroPhase.FOCUS
        }
        val nextSecs = nextPhase.defaultMinutes * 60
        _pomodoroState.value = PomodoroState(
            phase = nextPhase,
            totalSeconds = nextSecs,
            remainingSeconds = nextSecs,
            isRunning = false,
            completedFocusSessions = newCount
        )
        _statusBannerMessage.value = if (wasFocus) {
            "Pomodoro session #$newCount complete! Ready for ${nextPhase.fullLabel}."
        } else {
            "Break finished! Ready for your next Focus block."
        }
    }

    private fun currentProfileOrDefault(): LauncherProfile {
        return (profileState.value as? UiState.Success)?.data
            ?: LauncherProfile()
    }

    fun selectDeck(deckName: String) {
        _selectedDeck.value = deckName
        _isCardFlipped.value = false
        _showHint.value = false
    }

    fun flipCard() {
        _isCardFlipped.value = !_isCardFlipped.value
    }

    fun revealHint() {
        _showHint.value = true
    }

    fun setStudyAheadMode(enabled: Boolean) {
        _studyAheadMode.value = enabled
        _isCardFlipped.value = false
        _showHint.value = false
    }

    fun showBannerMessage(message: String?) {
        _statusBannerMessage.value = message
    }

    fun toggleDockSide() {
        val current = currentProfileOrDefault()
        val nextSide = if (DockSide.fromRaw(current.dockPosition) == DockSide.LEFT) {
            DockSide.RIGHT.name
        } else {
            DockSide.LEFT.name
        }
        saveSettings(current.copy(dockPosition = nextSide))
    }

    fun setDockSide(side: DockSide) {
        val current = currentProfileOrDefault()
        if (current.dockPosition != side.name) {
            saveSettings(current.copy(dockPosition = side.name))
        }
    }

    fun toggleCondensedThumbDock() {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(condensedThumbDock = !current.condensedThumbDock))
    }

    fun setThemeMode(mode: NeuThemeMode) {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(themeMode = mode.name))
    }

    fun toggleBatteryEcoMode() {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(batteryEcoMode = !current.batteryEcoMode))
    }

    fun updateDailyGoal(newGoal: Long) {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(dailyGoal = newGoal.coerceIn(5L, 200L)))
    }

    fun toggleAppInDock(appId: String) {
        val current = currentProfileOrDefault()
        val currentList = current.dockPackages.toMutableList()
        if (appId in currentList) {
            if (currentList.size <= 1) {
                _statusBannerMessage.value = "Keep at least one shortcut in the vertical dock"
                return
            }
            currentList.remove(appId)
        } else {
            if (currentList.size >= 8) {
                _statusBannerMessage.value = "Vertical dock holds up to 8 pinned apps"
                return
            }
            currentList.add(appId)
        }
        saveSettings(current.copy(dockPackages = currentList))
    }

    private fun saveSettings(updated: LauncherProfile) {
        viewModelScope.launch {
            val result = repository.updateLauncherSettings(
                dockPosition = updated.dockPosition,
                condensedThumbDock = updated.condensedThumbDock,
                themeMode = updated.themeMode,
                batteryEcoMode = updated.batteryEcoMode,
                dockPackages = updated.dockPackages,
                dailyGoal = updated.dailyGoal
            )
            result.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Could not save launcher preferences"
            }
        }
    }

    fun rateFlashcard(card: AnkiFlashcard, rating: ReviewRating) {
        _isCardFlipped.value = false
        _showHint.value = false
        val profile = currentProfileOrDefault()
        viewModelScope.launch {
            val result = repository.recordFlashcardReview(
                card = card,
                rating = rating,
                currentProfile = profile
            )
            result.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to record review"
            }
        }
    }

    fun addFlashcard(
        deckName: String,
        front: String,
        back: String,
        hint: String,
        tagsRaw: String
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        viewModelScope.launch {
            val result = repository.addFlashcard(
                deckName = deckName,
                front = front,
                back = back,
                hint = hint,
                tags = tags
            )
            result.onSuccess {
                _statusBannerMessage.value = "Added card to ${deckName.ifBlank { "General" }}"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to add flashcard"
            }
        }
    }

    fun updateFlashcard(
        cardId: String,
        deckName: String,
        front: String,
        back: String,
        hint: String,
        tagsRaw: String
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        viewModelScope.launch {
            val result = repository.updateFlashcardContent(
                cardId = cardId,
                deckName = deckName,
                front = front,
                back = back,
                hint = hint,
                tags = tags
            )
            result.onSuccess {
                _statusBannerMessage.value = "Updated flashcard"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to update flashcard"
            }
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            val result = repository.deleteFlashcard(cardId)
            result.onSuccess {
                _statusBannerMessage.value = "Flashcard removed"
                _isCardFlipped.value = false
                _showHint.value = false
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to delete flashcard"
            }
        }
    }

    fun restoreStarterDecks() {
        viewModelScope.launch {
            val result = repository.restoreStarterDecks()
            result.onSuccess {
                _statusBannerMessage.value = "Starter Anki decks restored"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to restore starter decks"
            }
        }
    }

    companion object {
        const val TAG = "LauncherVM"
        const val ALL_DECKS = "All Decks"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
