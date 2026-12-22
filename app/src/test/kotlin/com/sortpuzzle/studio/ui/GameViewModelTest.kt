package com.sortpuzzle.studio.ui

import com.sortpuzzle.engine.Mechanic
import com.sortpuzzle.engine.MatchingTopRule
import com.sortpuzzle.engine.SortItem
import com.sortpuzzle.studio.MemoryStore
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.LevelRepository
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.data.ProgressManager
import com.sortpuzzle.studio.levelJson
import com.sortpuzzle.studio.shippedLevels
import com.sortpuzzle.studio.solution
import com.sortpuzzle.studio.ui.screens.GameEvent
import com.sortpuzzle.studio.ui.screens.GameOverlay
import com.sortpuzzle.studio.ui.screens.GameUiState
import com.sortpuzzle.studio.ui.screens.GameViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Setup(val vm: GameViewModel, val store: MemoryStore, val events: List<GameEvent>) {
        val ui get() = vm.state.value
        val board get() = ui.session!!.state
        val saved get() = store.data.value
    }

    private fun TestScope.open(
        level: Int,
        progress: PlayerProgress = PlayerProgress(seenMechanics = Mechanic.entries.toSet()),
        store: MemoryStore = MemoryStore(progress),
        pack: () -> String = { levelJson },
    ): Setup {
        val scope: CoroutineScope = backgroundScope
        val io = StandardTestDispatcher(testScheduler)
        val vm = GameViewModel(level, LevelRepository(scope, io, pack), ProgressManager(store, scope), MatchingTopRule(), scope, io, Random(1))
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        settle()
        return Setup(vm, store, events)
    }

    /** Runs everything due now, but does not skip the celebration delay. */
    private fun TestScope.settle() = testScheduler.runCurrent()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test fun `solving a level by tapping records the win once`() = test {
        val game = open(6)
        solution(game.board).forEach { game.vm.tap(it.from); game.vm.tap(it.to); settle() }
        assertEquals(GameUiState.Phase.WON, game.ui.phase)
        assertEquals(1, game.saved.stats.wins)
        assertNull(game.saved.session)
        assertTrue(game.events.none { it is GameEvent.Won })
        testScheduler.advanceTimeBy(GameViewModel.WIN_CELEBRATION_MS + 1)
        settle()
        val won = game.events.filterIsInstance<GameEvent.Won>().single()
        assertEquals(3, won.summary.stars)
        assertEquals(game.ui.level!!.itemTypes.size, game.saved.stats.containersCompleted)
        game.vm.undo(); game.vm.tap(0); settle()
        assertEquals(1, game.saved.stats.wins)
    }

    @Test fun `dragging follows the same rules`() = test {
        val game = open(6)
        val move = solution(game.board).first()
        assertTrue(game.vm.beginDrag(move.from) > 0)
        assertFalse(game.vm.drop(move.from, null))
        assertFalse(game.vm.drop(move.from, move.from))
        assertTrue(game.vm.drop(move.from, move.to))
        assertEquals(1, game.board.moves)
        val empty = game.board.containers.indexOfFirst { it.isEmpty }
        assertEquals(0, game.vm.beginDrag(empty))
    }

    @Test fun `tapping another filled basket moves the selection`() = test {
        val game = open(6)
        val state = game.board
        val (a, b) = state.containers.indices.flatMap { x -> state.containers.indices.map { x to it } }.first { (x, y) ->
            x != y && state.containers[x].top != null && state.containers[y].top != null && state.containers[x].top!!.type != state.containers[y].top!!.type
        }
        game.vm.tap(a)
        assertEquals(a, game.ui.selected)
        game.vm.tap(b)
        assertEquals(b, game.ui.selected)
        game.vm.tap(b)
        assertNull(game.ui.selected)
        assertEquals(0, game.board.moves)
    }

    @Test fun `every move is saved and the next visit resumes it`() = test {
        val store = MemoryStore()
        val first = open(6, store = store)
        solution(first.board).take(3).forEach { first.vm.tap(it.from); first.vm.tap(it.to) }
        settle()
        assertEquals(first.ui.session, first.saved.session)
        val second = open(6, store = store)
        assertEquals(first.ui.session, second.ui.session)
        second.vm.undo()
        assertEquals(2, second.board.moves)
        // Another level must not pick up this board.
        assertEquals(0, open(7, store = store).board.moves)
    }

    @Test fun `a save that does not fit the level is ignored`() = test {
        val foreign = shippedLevels[8].newSession().copy(levelId = 6)
        assertEquals(shippedLevels[5].newSession(), open(6, PlayerProgress(session = foreign)).ui.session)
    }

    @Test fun `hint costs one and points at a legal move`() = test {
        val game = open(8)
        game.vm.useBooster(Booster.HINT)
        assertTrue(game.ui.busy)
        settle()
        val hint = game.ui.hint!!
        assertEquals(2, game.saved.boosterCount(Booster.HINT))
        game.vm.useBooster(Booster.HINT); settle()
        assertEquals("a visible hint is not charged twice", 2, game.saved.boosterCount(Booster.HINT))
        game.vm.tap(hint.from); game.vm.tap(hint.to)
        assertEquals(1, game.board.moves)
        assertNull(game.ui.hint)
    }

    @Test fun `input waits while a booster is working`() = test {
        val game = open(8)
        val move = solution(game.board).first()
        game.vm.useBooster(Booster.SHUFFLE)
        game.vm.tap(move.from); game.vm.tap(move.to)
        assertEquals(0, game.board.moves)
        settle()
        assertFalse(game.ui.busy)
    }

    @Test fun `shuffle saves the new board and costs one`() = test {
        val game = open(9)
        val before = game.board
        game.vm.useBooster(Booster.SHUFFLE); settle()
        assertNotEquals(before, game.board)
        assertEquals(1, game.saved.boosterCount(Booster.SHUFFLE))
        assertEquals(game.ui.session, game.saved.session)
        assertFalse(game.ui.session!!.canUndo)
        solution(game.board)
    }

    @Test fun `extra basket is limited and survives a restart`() = test {
        val game = open(9, PlayerProgress(boosters = mapOf(Booster.EXTRA_CONTAINER to 5)))
        val count = game.board.containers.size
        repeat(3) { game.vm.useBooster(Booster.EXTRA_CONTAINER); settle() }
        assertEquals(count + 2, game.board.containers.size)
        assertEquals(3, game.saved.boosterCount(Booster.EXTRA_CONTAINER))
        val move = solution(game.board).first()
        game.vm.tap(move.from); game.vm.tap(move.to)
        game.vm.askRestart()
        assertEquals(GameOverlay.ConfirmRestart, game.ui.overlay)
        game.vm.restart(); settle()
        assertEquals(count + 2, game.board.containers.size)
        assertEquals(0, game.board.moves)
    }

    @Test fun `an empty booster can be bought or earned`() = test {
        val game = open(9, PlayerProgress(coins = 30, boosters = emptyMap()))
        game.vm.useBooster(Booster.HINT)
        assertEquals(GameOverlay.GetBooster(Booster.HINT), game.ui.overlay)
        game.vm.buyBooster(Booster.HINT); settle()
        assertNull(game.ui.overlay)
        assertEquals(0, game.ui.coins)
        assertEquals(1, game.ui.boosters[Booster.HINT])
        game.vm.useBooster(Booster.SHUFFLE)
        game.vm.buyBooster(Booster.SHUFFLE); settle()
        assertNotNull("too expensive, so the offer stays open", game.ui.overlay)
        game.vm.onBoosterEarned(Booster.SHUFFLE); settle()
        assertEquals(1, game.ui.boosters[Booster.SHUFFLE])
    }

    @Test fun `a dead end is reported without charging the hint`() = test {
        // Same fruit as level 6, arranged so that no top matches a basket with room.
        val level = shippedLevels[5].newSession()
        val (a, b, c, d) = shippedLevels[5].itemTypes.toList()
        val full = listOf(d, c, b, a)
        val arrangement = listOf(full, full, full, listOf(d), listOf(c), listOf(a, b))
        var id = 0
        val lost = level.copy(
            state = level.state.copy(
                containers = level.state.containers.zip(arrangement) { box, types -> box.copy(items = types.map { SortItem(id++, it) }) },
            ),
        )
        val game = open(6, PlayerProgress(session = lost))
        assertTrue(game.ui.stuck)
        game.vm.useBooster(Booster.HINT); settle()
        assertEquals(GameOverlay.DeadEnd, game.ui.overlay)
        assertEquals(3, game.saved.boosterCount(Booster.HINT))
        game.vm.dismissOverlay()
        game.vm.useBooster(Booster.EXTRA_CONTAINER); settle()
        assertFalse(game.ui.stuck)
    }

    @Test fun `the first level teaches with free hints`() = test {
        val game = open(1)
        var steps = 0
        while (game.ui.phase == GameUiState.Phase.PLAYING && steps++ < 20) {
            val hint = game.ui.hint!!
            game.vm.tap(hint.from); game.vm.tap(hint.to); settle()
        }
        assertEquals(GameUiState.Phase.WON, game.ui.phase)
        assertEquals(3, game.saved.boosterCount(Booster.HINT))
        assertFalse(open(1, game.saved).ui.tutorial)
    }

    @Test fun `new mechanics are explained once`() = test {
        val game = open(11, PlayerProgress())
        assertEquals(GameOverlay.Introduce(Mechanic.HIDDEN_ITEMS), game.ui.overlay)
        game.vm.tap(0)
        assertNull("the board waits for the dialog", game.ui.selected)
        game.vm.dismissOverlay(); settle()
        assertNull(open(11, game.saved).ui.overlay)
    }

    @Test fun `loading problems end in an error state that can recover`() = test {
        assertEquals(GameUiState.Phase.FAILED, open(999).ui.phase)
        var broken = true
        val game = open(3, pack = { if (broken) throw IOException("disk") else levelJson })
        assertEquals(GameUiState.Phase.FAILED, game.ui.phase)
        broken = false
        game.vm.load(); settle()
        assertEquals(GameUiState.Phase.PLAYING, game.ui.phase)
    }
}
