package com.example.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdaptiveCardSizeMode
import com.example.data.AnkiFlashcard
import com.example.data.AnkiMediaAndPackageHelper
import com.example.data.CardImageSideMode
import com.example.data.DockSide
import com.example.data.LauncherProfile
import com.example.data.NeuAnkiRepository
import com.example.data.ReviewRating
import com.example.data.UiState
import com.example.ui.theme.CustomThemeColors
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

    private val _studyCardCursorIndex = MutableStateFlow(0)
    val studyCardCursorIndex: StateFlow<Int> = _studyCardCursorIndex.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _pomodoroState = MutableStateFlow(PomodoroState())
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()

    private var pomodoroTickerJob: Job? = null
    private var pomodoroTargetEndElapsedRealtimeMs: Long? = null
    private var isLauncherInForeground: Boolean = true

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
        val nowRealtime = SystemClock.elapsedRealtime()
        pomodoroTargetEndElapsedRealtimeMs = nowRealtime + startRemaining * 1000L
        _pomodoroState.value = current.copy(remainingSeconds = startRemaining, isRunning = true)
        if (isLauncherInForeground) {
            launchForegroundPomodoroTicker()
        }
    }

    /**
     * Runs the 1-second UI countdown ticker ONLY while the launcher is actively in the foreground.
     * When the app is not in use (backgrounded or screen off), this job is cancelled immediately
     * so 0% CPU is used, and elapsed time is resolved via monotonic timestamp math on resume.
     */
    private fun launchForegroundPomodoroTicker() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = viewModelScope.launch {
            while (_pomodoroState.value.isRunning && isLauncherInForeground) {
                delay(1000L)
                val state = _pomodoroState.value
                val targetEnd = pomodoroTargetEndElapsedRealtimeMs
                if (!state.isRunning || targetEnd == null) break
                val remainingMs = targetEnd - SystemClock.elapsedRealtime()
                if (remainingMs > 0L) {
                    val nextRem = ((remainingMs + 999L) / 1000L).toInt()
                    if (nextRem != state.remainingSeconds) {
                        _pomodoroState.value = state.copy(remainingSeconds = nextRem)
                    }
                } else {
                    pomodoroTargetEndElapsedRealtimeMs = null
                    handlePomodoroPhaseCompleted(state)
                    break
                }
            }
        }
    }

    /**
     * Called when the launcher leaves the foreground or screen turns off.
     * Immediately halts all active coroutine tickers so the app consumes zero background battery.
     */
    fun onAppBackgrounded() {
        isLauncherInForeground = false
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
    }

    /**
     * Called when the launcher returns to the foreground.
     * Reconciles any running Pomodoro session using monotonic timestamp math without background polling.
     */
    fun onAppForegrounded() {
        isLauncherInForeground = true
        val state = _pomodoroState.value
        val targetEnd = pomodoroTargetEndElapsedRealtimeMs
        if (state.isRunning && targetEnd != null) {
            val remainingMs = targetEnd - SystemClock.elapsedRealtime()
            if (remainingMs <= 0L) {
                pomodoroTargetEndElapsedRealtimeMs = null
                handlePomodoroPhaseCompleted(state)
            } else {
                val syncedSeconds = ((remainingMs + 999L) / 1000L).toInt()
                _pomodoroState.value = state.copy(remainingSeconds = syncedSeconds)
                launchForegroundPomodoroTicker()
            }
        }
    }

    private fun pausePomodoro() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
        val state = _pomodoroState.value
        val targetEnd = pomodoroTargetEndElapsedRealtimeMs
        val syncedRemaining = if (targetEnd != null) {
            val remMs = (targetEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            ((remMs + 999L) / 1000L).toInt()
        } else {
            state.remainingSeconds
        }
        pomodoroTargetEndElapsedRealtimeMs = null
        _pomodoroState.value = state.copy(
            remainingSeconds = syncedRemaining,
            isRunning = false
        )
    }

    fun resetPomodoro() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = null
        pomodoroTargetEndElapsedRealtimeMs = null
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
        pomodoroTargetEndElapsedRealtimeMs = null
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
        if (current.isRunning) {
            pomodoroTargetEndElapsedRealtimeMs = SystemClock.elapsedRealtime() + newRemaining * 1000L
        }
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
        _studyCardCursorIndex.value = 0
        _isCardFlipped.value = false
        _showHint.value = false
    }

    fun cycleNextDeck(availableDecks: List<String>) {
        stepAnkiDeck(stepDelta = 1, availableDecks = availableDecks)
    }

    fun stepAnkiDeck(stepDelta: Int, availableDecks: List<String>) {
        val list = if (availableDecks.isEmpty()) {
            listOf(ALL_DECKS)
        } else {
            listOf(ALL_DECKS) + availableDecks.filter { it != ALL_DECKS }
        }
        val currentIdx = list.indexOf(_selectedDeck.value).takeIf { it >= 0 } ?: 0
        val count = list.size
        val nextIdx = ((currentIdx + stepDelta) % count + count) % count
        val nextDeck = list[nextIdx]
        selectDeck(nextDeck)
        _statusBannerMessage.value = "Active Anki Deck: $nextDeck"
    }

    fun stepStudyCardCursor(
        stepDelta: Int,
        dueCardsCount: Int,
        totalDeckCardsCount: Int
    ) {
        if (totalDeckCardsCount <= 0) return
        if (dueCardsCount <= 0 && !_studyAheadMode.value) {
            _studyAheadMode.value = true
        }
        val effectiveQueueSize = if (dueCardsCount > 0 || !_studyAheadMode.value) {
            dueCardsCount.coerceAtLeast(1)
        } else {
            totalDeckCardsCount.coerceAtLeast(1)
        }
        val current = _studyCardCursorIndex.value
        val next = ((current + stepDelta) % effectiveQueueSize + effectiveQueueSize) % effectiveQueueSize
        _studyCardCursorIndex.value = next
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
        _studyCardCursorIndex.value = 0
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

    fun setCustomThemeColors(colors: CustomThemeColors) {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(themeMode = colors.serialize()))
    }

    fun setAdaptiveCardSizeMode(mode: AdaptiveCardSizeMode) {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(adaptiveCardSizeMode = mode.name))
    }

    fun cycleAdaptiveCardSizeMode() {
        val current = currentProfileOrDefault()
        val entries = AdaptiveCardSizeMode.entries
        val currentMode = AdaptiveCardSizeMode.fromRaw(current.adaptiveCardSizeMode)
        val nextMode = entries[(currentMode.ordinal + 1) % entries.size]
        saveSettings(current.copy(adaptiveCardSizeMode = nextMode.name))
        _statusBannerMessage.value = "Study Card Layout: ${nextMode.label}"
    }

    fun toggleBatteryEcoMode() {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(batteryEcoMode = !current.batteryEcoMode))
    }

    fun updateDailyGoal(newGoal: Long) {
        val current = currentProfileOrDefault()
        saveSettings(current.copy(dailyGoal = newGoal.coerceIn(5L, 200L)))
    }

    fun normalizedDockItems(rawDockPackages: List<String>): List<String> {
        return if (DOCK_ITEM_POMODORO in rawDockPackages) {
            rawDockPackages.distinct()
        } else {
            (listOf(DOCK_ITEM_POMODORO) + rawDockPackages).distinct()
        }
    }

    fun toggleAppInDock(appId: String) {
        if (appId == DOCK_ITEM_POMODORO) return
        val current = currentProfileOrDefault()
        val currentList = normalizedDockItems(current.dockPackages).toMutableList()
        val appCount = currentList.count { it != DOCK_ITEM_POMODORO }
        if (appId in currentList) {
            if (appCount <= 1) {
                _statusBannerMessage.value = "Keep at least one app shortcut in the vertical dock"
                return
            }
            currentList.remove(appId)
        } else {
            if (appCount >= 10) {
                _statusBannerMessage.value = "Vertical dock holds up to 10 pinned apps"
                return
            }
            currentList.add(appId)
        }
        saveSettings(current.copy(dockPackages = currentList))
    }

    fun moveAppInDock(itemId: String, delta: Int) {
        val current = currentProfileOrDefault()
        val currentList = normalizedDockItems(current.dockPackages).toMutableList()
        val idx = currentList.indexOf(itemId)
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, currentList.lastIndex)
        if (targetIdx == idx) return
        val item = currentList.removeAt(idx)
        currentList.add(targetIdx, item)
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
                dailyGoal = updated.dailyGoal,
                adaptiveCardSizeMode = updated.adaptiveCardSizeMode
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
        tagsRaw: String,
        frontImagePath: String = "",
        backImagePath: String = "",
        imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
        occlusionRectsJson: String = ""
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        viewModelScope.launch {
            val result = repository.addFlashcard(
                deckName = deckName,
                front = front,
                back = back,
                hint = hint,
                tags = tags,
                frontImagePath = frontImagePath,
                backImagePath = backImagePath,
                imageSideMode = imageSideMode,
                occlusionRectsJson = occlusionRectsJson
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
        tagsRaw: String,
        frontImagePath: String = "",
        backImagePath: String = "",
        imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
        occlusionRectsJson: String = ""
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        viewModelScope.launch {
            val result = repository.updateFlashcardContent(
                cardId = cardId,
                deckName = deckName,
                front = front,
                back = back,
                hint = hint,
                tags = tags,
                frontImagePath = frontImagePath,
                backImagePath = backImagePath,
                imageSideMode = imageSideMode,
                occlusionRectsJson = occlusionRectsJson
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

    fun importAnkiPackageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _statusBannerMessage.value = "Importing Anki package..."
            val result = AnkiMediaAndPackageHelper.importPackageFromUri(context, uri, repository)
            result.onSuccess { report ->
                _statusBannerMessage.value = report.summaryMessage
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to import .apkg / .colpkg"
            }
        }
    }

    fun exportAnkiPackageToUri(
        context: Context,
        uri: Uri,
        isColpkg: Boolean,
        deckFilter: String?
    ) {
        viewModelScope.launch {
            _statusBannerMessage.value = if (isColpkg) "Exporting .colpkg collection..." else "Exporting .apkg deck..."
            val result = AnkiMediaAndPackageHelper.exportPackageToUri(
                context = context,
                targetUri = uri,
                isColpkg = isColpkg,
                deckFilter = deckFilter,
                repository = repository
            )
            result.onSuccess { report ->
                _statusBannerMessage.value = report.summaryMessage
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to export Anki package"
            }
        }
    }

    fun importSampleVisualApkgDeck(context: Context) {
        viewModelScope.launch {
            val result = AnkiMediaAndPackageHelper.importSampleVisualApkgDeck(context, repository)
            result.onSuccess { report ->
                _selectedDeck.value = "NeuDeck Visual Bio (.apkg)"
                _isCardFlipped.value = false
                _statusBannerMessage.value = report.summaryMessage
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Failed to load sample .apkg deck"
            }
        }
    }

    companion object {
        const val TAG = "LauncherVM"
        const val ALL_DECKS = "All Decks"
        const val DOCK_ITEM_POMODORO = "__POMODORO__"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        /**
         * Expands deck names including hierarchical subdecks (`Parent::Subdeck`) so the Tactile Side Wheel
         * and deck selector pills can scroll across parent decks and subdecks seamlessly.
         */
        fun buildDecksAndSubdecks(flashcards: List<AnkiFlashcard>): List<String> {
            val allNames = linkedSetOf<String>()
            flashcards.map { it.deckName.trim() }
                .filter { it.isNotEmpty() }
                .forEach { rawDeck ->
                    if ("::" in rawDeck) {
                        val segments = rawDeck.split("::").map { it.trim() }.filter { it.isNotEmpty() }
                        var prefix = ""
                        for (seg in segments) {
                            prefix = if (prefix.isEmpty()) seg else "$prefix::$seg"
                            allNames.add(prefix)
                        }
                    } else {
                        allNames.add(rawDeck)
                    }
                }
            return allNames.sorted()
        }

        fun filterCardsForDeckOrSubdeck(
            flashcards: List<AnkiFlashcard>,
            selectedDeck: String
        ): List<AnkiFlashcard> {
            return if (selectedDeck == ALL_DECKS) {
                flashcards
            } else {
                flashcards.filter { card ->
                    card.deckName == selectedDeck || card.deckName.startsWith("$selectedDeck::")
                }
            }
        }
    }
}
