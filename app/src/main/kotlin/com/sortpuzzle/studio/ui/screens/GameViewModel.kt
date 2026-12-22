package com.sortpuzzle.studio.ui.screens

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sortpuzzle.engine.GameSession
import com.sortpuzzle.engine.GameState
import com.sortpuzzle.engine.HintProvider
import com.sortpuzzle.engine.HintResult
import com.sortpuzzle.engine.LevelConfig
import com.sortpuzzle.engine.Mechanic
import com.sortpuzzle.engine.Move
import com.sortpuzzle.engine.MoveCheck
import com.sortpuzzle.engine.MoveController
import com.sortpuzzle.engine.MoveResult
import com.sortpuzzle.engine.MoveValidator
import com.sortpuzzle.engine.RejectReason
import com.sortpuzzle.engine.Shuffler
import com.sortpuzzle.engine.SortingRule
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.LevelRepository
import com.sortpuzzle.studio.data.LevelsState
import com.sortpuzzle.studio.data.ProgressManager
import com.sortpuzzle.studio.data.Reward
import com.sortpuzzle.studio.data.WinSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

sealed interface GameOverlay {
    data class Introduce(val mechanic: Mechanic) : GameOverlay
    data class GetBooster(val booster: Booster) : GameOverlay
    data object ConfirmRestart : GameOverlay
    data object DeadEnd : GameOverlay
}

data class GameUiState(
    val phase: Phase = Phase.LOADING,
    val level: LevelConfig? = null,
    val session: GameSession? = null,
    val selected: Int? = null,
    /** Move currently pointed out, either by a hint or by the tutorial. */
    val hint: Move? = null,
    val tutorial: Boolean = false,
    val overlay: GameOverlay? = null,
    /** No useful move is left, so the player needs undo or a booster. */
    val stuck: Boolean = false,
    val busy: Boolean = false,
    val boosters: Map<Booster, Int> = emptyMap(),
    val coins: Int = 0,
) {
    enum class Phase { LOADING, FAILED, PLAYING, WON }

    val canAddContainer: Boolean get() = (session?.extraContainers ?: 0) < MAX_EXTRA_CONTAINERS

    companion object {
        const val MAX_EXTRA_CONTAINERS = 2
    }
}

enum class Haptic { LIGHT, REJECT, SUCCESS }

/** One-off effects. Anything that must survive rotation belongs in [GameUiState] instead. */
sealed interface GameEvent {
    data class Sound(val sfx: Sfx, val rate: Float = 1f) : GameEvent
    data class Vibrate(val haptic: Haptic) : GameEvent
    data class Shake(val container: Int) : GameEvent
    data class Burst(val container: Int, val type: Int) : GameEvent
    data class Message(@param:StringRes val text: Int) : GameEvent
    data class Won(val summary: WinSummary) : GameEvent
}

/**
 * Runs one level. All rules live in the engine; this class sequences them with saving, boosters
 * and feedback. [persistScope] outlives the screen so that leaving never drops a save.
 */
class GameViewModel(
    private val levelId: Int,
    private val levels: LevelRepository,
    private val progress: ProgressManager,
    rule: SortingRule,
    private val persistScope: CoroutineScope,
    private val solverDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val validator = MoveValidator(rule)
    private val controller = MoveController(validator)
    private val hints = HintProvider(validator)
    private val shuffler = Shuffler(validator)

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val eventChannel = Channel<GameEvent>(Channel.UNLIMITED)
    val events = eventChannel.receiveAsFlow()

    private var tutorialJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            progress.progress.filterNotNull().collect { p ->
                _state.update { it.copy(boosters = p.boosters, coins = p.coins) }
            }
        }
    }

    fun load() {
        _state.update { it.copy(phase = GameUiState.Phase.LOADING) }
        viewModelScope.launch {
            if (levels.state.value is LevelsState.Failed) levels.load()
            val manager = levels.manager()
            val level = manager?.level(levelId)
            if (level == null) {
                _state.update { it.copy(phase = GameUiState.Phase.FAILED) }
                return@launch
            }
            val saved = progress.progress.filterNotNull().first()
            val session = saved.session?.takeIf { it.canResume(level) } ?: level.newSession()
            val introduce = manager.mechanicIntroductions.entries
                .firstOrNull { (mechanic, id) -> id == levelId && mechanic !in saved.seenMechanics }?.key
            _state.update {
                it.copy(
                    phase = GameUiState.Phase.PLAYING,
                    level = level,
                    session = session,
                    tutorial = levelId <= TUTORIAL_LEVELS && levelId !in saved.completedLevels,
                    overlay = introduce?.let(GameOverlay::Introduce),
                    stuck = !validator.hasUsefulMove(session.state),
                )
            }
            refreshTutorial()
        }
    }

    /** A save made with a different level pack must not be mixed into this level. */
    private fun GameSession.canResume(level: LevelConfig): Boolean {
        fun GameState.census() = containers.flatMap { c -> c.items.map { it.type } }.sorted()
        return levelId == level.id && !state.isSolved && state.setSize == level.setSize &&
            state.containers.size == level.containers.size + extraContainers &&
            state.census() == level.initialState().census()
    }

    // region Moves

    private val playing get() = _state.value.phase == GameUiState.Phase.PLAYING && _state.value.overlay == null

    /** The board holds still while a booster is being worked out, so its result always fits. */
    private val acceptsInput get() = playing && !_state.value.busy

    /** How many items can be dragged out of [container]; explains itself when it is none. */
    fun beginDrag(container: Int): Int {
        val session = _state.value.session
        if (!acceptsInput || session == null) return 0
        val count = validator.liftableCount(session.state, container)
        if (count == 0) refuse(container, validator.pickUpProblem(session.state, container))
        else {
            _state.update { it.copy(selected = null) }
            emit(GameEvent.Sound(Sfx.PICK))
        }
        return count
    }

    /** Finishes a drag. Returns false when the items have to go back. */
    fun drop(from: Int, to: Int?): Boolean {
        if (!acceptsInput || to == null || to == from) return false
        return tryMove(from, to)
    }

    fun tap(container: Int) {
        val current = _state.value
        val session = current.session ?: return
        if (!acceptsInput || container !in session.state.containers.indices) return
        val selected = current.selected
        when {
            selected == container -> _state.update { it.copy(selected = null) }
            selected == null -> pick(session.state, container)
            tryMove(selected, container, quiet = true) -> Unit
            // Tapping another filled basket most likely means "I want that one instead".
            validator.pickUpProblem(session.state, container) == null -> pick(session.state, container)
            else -> {
                val check = validator.check(session.state, selected, container)
                refuse(container, (check as? MoveCheck.Rejected)?.reason)
            }
        }
    }

    private fun pick(state: GameState, container: Int) {
        val problem = validator.pickUpProblem(state, container)
        if (problem != null) return refuse(container, problem)
        _state.update { it.copy(selected = container) }
        emit(GameEvent.Sound(Sfx.PICK))
        emit(GameEvent.Vibrate(Haptic.LIGHT))
    }

    private fun tryMove(from: Int, to: Int, quiet: Boolean = false): Boolean {
        val session = _state.value.session ?: return false
        return when (val result = controller.move(session, from, to)) {
            is MoveResult.Rejected -> {
                if (!quiet) refuse(to, result.reason)
                false
            }
            is MoveResult.Moved -> {
                onMoved(result)
                true
            }
        }
    }

    private fun onMoved(result: MoveResult.Moved) {
        val session = result.session
        val completed = result.completed
        emit(GameEvent.Sound(Sfx.DROP, rate = .95f + .1f * random.nextFloat()))
        if (completed != null) {
            emit(GameEvent.Sound(Sfx.COMPLETE, rate = 1f + .04f * session.state.completedCount.coerceAtMost(8)))
            emit(GameEvent.Vibrate(Haptic.SUCCESS))
            emit(GameEvent.Burst(completed, session.state.containers[completed].items.first().type))
        } else {
            emit(GameEvent.Vibrate(Haptic.LIGHT))
        }
        if (result.unlocked.isNotEmpty()) emit(GameEvent.Sound(Sfx.UNLOCK))

        val won = session.state.isSolved
        show(session, phase = if (won) GameUiState.Phase.WON else GameUiState.Phase.PLAYING)
        save(session.takeUnless { won }, moves = 1, containers = if (completed != null) 1 else 0)
        if (won) finish(session)
    }

    private fun finish(session: GameSession) {
        val par = _state.value.level?.par ?: return
        val recorded = CompletableDeferred<WinSummary>()
        persistScope.launch { recorded.complete(progress.recordWin(levelId, session.state.moves, par)) }
        viewModelScope.launch {
            emit(GameEvent.Sound(Sfx.WIN))
            delay(WIN_CELEBRATION_MS)
            emit(GameEvent.Won(recorded.await()))
        }
    }

    private fun refuse(container: Int, reason: RejectReason?) {
        val message = when (reason) {
            RejectReason.SOURCE_LOCKED, RejectReason.TARGET_LOCKED -> R.string.reject_locked
            RejectReason.TARGET_WRONG_LABEL -> R.string.reject_label
            RejectReason.TARGET_OUTPUT_ONLY -> R.string.reject_output_only
            else -> null
        }
        _state.update { it.copy(selected = null) }
        emit(GameEvent.Shake(container))
        emit(GameEvent.Sound(Sfx.ERROR))
        emit(GameEvent.Vibrate(Haptic.REJECT))
        if (message != null) emit(GameEvent.Message(message))
    }

    // endregion
    // region Controls and boosters

    fun undo() {
        val session = _state.value.session ?: return
        if (!acceptsInput || !session.canUndo) return
        emit(GameEvent.Sound(Sfx.DROP, rate = 1.25f))
        controller.undo(session).let { show(it); save(it) }
    }

    fun askRestart() {
        if (!acceptsInput) return
        if ((_state.value.session?.state?.moves ?: 0) == 0) return
        _state.update { it.copy(overlay = GameOverlay.ConfirmRestart, selected = null) }
    }

    fun restart() {
        val current = _state.value
        val session = current.session ?: return
        val level = current.level ?: return
        if (current.phase != GameUiState.Phase.PLAYING) return
        _state.update { it.copy(overlay = null) }
        emit(GameEvent.Sound(Sfx.SHUFFLE))
        controller.restart(session, level).let { show(it); save(it) }
    }

    fun useBooster(booster: Booster) {
        val current = _state.value
        val session = current.session ?: return
        if (!acceptsInput) return
        if (booster == Booster.HINT && current.hint != null) return
        if (booster == Booster.EXTRA_CONTAINER && !current.canAddContainer) {
            emit(GameEvent.Message(R.string.extra_limit))
            return
        }
        if ((progress.progress.value?.boosterCount(booster) ?: 0) <= 0) {
            _state.update { it.copy(overlay = GameOverlay.GetBooster(booster), selected = null) }
            return
        }
        when (booster) {
            Booster.HINT -> think(session, hints::hint) { result ->
                when (result) {
                    is HintResult.Suggestion -> spend(booster, null) { _state.update { it.copy(hint = result.move, selected = null) } }
                    HintResult.DeadEnd -> _state.update { it.copy(overlay = GameOverlay.DeadEnd, selected = null) }
                    HintResult.NotFound -> Unit
                }
            }
            Booster.SHUFFLE -> think(session, { shuffler.shuffle(it, random) }) { board ->
                if (board == null) emit(GameEvent.Message(R.string.shuffle_failed))
                else {
                    val shuffled = controller.replaceBoard(session, board)
                    spend(booster, shuffled) { emit(GameEvent.Sound(Sfx.SHUFFLE)); show(shuffled) }
                }
            }
            Booster.EXTRA_CONTAINER -> think(session, { controller.addContainer(session) }) { extended ->
                spend(booster, extended) { emit(GameEvent.Sound(Sfx.UNLOCK)); show(extended) }
            }
        }
    }

    /** Runs [search] off the main thread, then [use]s the answer unless the level was left or reset. */
    private fun <T> think(session: GameSession, search: (GameState) -> T, use: suspend (T) -> Unit) {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val result = withContext(solverDispatcher) { search(session.state) }
                if (_state.value.session === session && playing) use(result)
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private suspend fun spend(booster: Booster, session: GameSession?, onSuccess: () -> Unit) {
        if (progress.consumeBooster(booster, session)) onSuccess()
        else _state.update { it.copy(overlay = GameOverlay.GetBooster(booster)) }
    }

    fun buyBooster(booster: Booster) {
        viewModelScope.launch {
            if (progress.buyBooster(booster)) {
                emit(GameEvent.Sound(Sfx.COIN))
                dismissOverlay()
            } else {
                emit(GameEvent.Sound(Sfx.ERROR))
            }
        }
    }

    /** Called after a rewarded ad was watched to the end. */
    fun onBoosterEarned(booster: Booster) {
        persistScope.launch { progress.grant(Reward(boosters = mapOf(booster to 1))) }
        emit(GameEvent.Sound(Sfx.COIN))
        dismissOverlay()
    }

    fun dismissOverlay() {
        val overlay = _state.value.overlay
        if (overlay is GameOverlay.Introduce) persistScope.launch { progress.markMechanicSeen(overlay.mechanic) }
        _state.update { it.copy(overlay = null) }
    }

    // endregion

    private fun show(session: GameSession, phase: GameUiState.Phase = GameUiState.Phase.PLAYING) {
        _state.update {
            it.copy(
                session = session,
                phase = phase,
                selected = null,
                hint = null,
                stuck = phase == GameUiState.Phase.PLAYING && !validator.hasUsefulMove(session.state),
            )
        }
        refreshTutorial()
    }

    /** During the tutorial the next good move is always pointed out, free of charge. */
    private fun refreshTutorial() {
        tutorialJob?.cancel()
        val current = _state.value
        val session = current.session ?: return
        if (!current.tutorial || current.phase != GameUiState.Phase.PLAYING) return
        tutorialJob = viewModelScope.launch {
            val hint = withContext(solverDispatcher) { hints.hint(session.state) }
            if (_state.value.session === session) {
                _state.update { it.copy(hint = (hint as? HintResult.Suggestion)?.move) }
            }
        }
    }

    private fun save(session: GameSession?, moves: Int = 0, containers: Int = 0) {
        persistScope.launch { progress.saveSession(session, moves, containers) }
    }

    private fun emit(event: GameEvent) {
        eventChannel.trySend(event)
    }

    companion object {
        const val TUTORIAL_LEVELS = 2
        const val WIN_CELEBRATION_MS = 1_100L
    }
}
