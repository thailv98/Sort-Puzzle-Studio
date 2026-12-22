package com.sortpuzzle.studio.data

import com.sortpuzzle.engine.Container
import com.sortpuzzle.engine.GameSession
import com.sortpuzzle.engine.GameState
import com.sortpuzzle.engine.MoveRecord
import com.sortpuzzle.engine.SortItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Uses a real DataStore on a real file; closing the scope stands in for the process being killed. */
class ProgressManagerTest {
    @get:Rule val folder = TemporaryFolder()
    private val file by lazy { File(folder.root, "progress.json") }

    private fun <T> process(block: suspend (ProgressManager) -> T): T = runBlocking {
        val job = Job()
        val scope = CoroutineScope(job + Dispatchers.IO)
        try {
            block(ProgressManager(ProgressManager.createStore(scope) { file }, scope))
        } finally {
            job.cancelAndJoin()
        }
    }

    private suspend fun ProgressManager.current() = progress.filterNotNull().first()

    @Test fun `progress survives a restart of the process`() {
        val session = GameSession(
            3, GameState(4, listOf(Container(0, 4, listOf(SortItem(0, 1, hidden = true), SortItem(1, 2))), Container(1, 2, accepts = 1)), moves = 7),
            history = listOf(MoveRecord(0, 1, 1)), extraContainers = 1,
        )
        process {
            it.recordWin(1, 8, 7)
            it.claimDaily(20_000)
            it.updateSettings { s -> s.copy(music = false) }
            it.setContainerStyle("pail")
            it.saveSession(session, moves = 1, containersCompleted = 1)
        }
        val saved = process { it.current() }
        assertEquals(setOf(1), saved.completedLevels)
        assertEquals(session, saved.session)
        assertFalse(saved.settings.music)
        assertEquals("pail", saved.containerStyle)
        assertEquals(20_000L, saved.daily.lastClaimDay)
        assertEquals(Stats(moves = 1, containersCompleted = 1, wins = 1, dailyClaims = 1), saved.stats)
    }

    @Test fun `a damaged save falls back to a fresh start`() {
        for (content in listOf("not json", "{\"coins\":\"many\"}", "")) {
            file.writeText(content)
            assertEquals(PlayerProgress(), process { it.current() })
            process { it.grant(Reward(coins = 5)) }
            assertEquals(105, process { it.current() }.coins)
        }
    }

    @Test fun `saves from other versions load`() {
        file.writeText("""{"coins":42,"fieldFromTheFuture":[1,2],"settings":{"sound":false}}""")
        val saved = process { it.current() }
        assertEquals(42, saved.coins)
        assertFalse(saved.settings.sound)
        assertTrue(saved.settings.music)
        assertEquals(3, saved.boosterCount(Booster.HINT))
    }

    @Test fun `parallel updates are not lost`() {
        process { manager -> coroutineScope { List(50) { launch { manager.grant(Reward(coins = 1)) } }.joinAll() } }
        assertEquals(150, process { it.current() }.coins)
    }

    @Test fun `reset keeps purchases, settings and the daily claim`() {
        process {
            it.recordWin(1, 8, 7)
            it.setEntitlements(Entitlements(premium = true))
            it.updateSettings { s -> s.copy(sound = false) }
            it.claimDaily(9)
            it.resetProgress()
        }
        val saved = process { it.current() }
        assertTrue(saved.results.isEmpty())
        assertTrue(saved.entitlements.premium)
        assertFalse(saved.settings.sound)
        assertEquals(9L, saved.daily.lastClaimDay)
    }
}
