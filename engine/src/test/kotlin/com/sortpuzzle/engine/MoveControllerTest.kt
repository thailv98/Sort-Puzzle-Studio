package com.sortpuzzle.engine

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveControllerTest {

    @Test fun `move transfers items and counts`() {
        val next = board(box("abb"), box("b")).session().play(0, 1)
        assertEquals(listOf("a", "bbb"), next.state.text())
        assertEquals(1, next.state.moves)
    }

    @Test fun `rejected move leaves the session untouched`() {
        val result = controller.move(board(box("ab"), box("ba")).session(), 0, 1)
        assertEquals(MoveResult.Rejected(RejectReason.MISMATCH), result)
    }

    @Test fun `finishing a container is reported and freezes it`() {
        val result = controller.move(board(box("aaa"), box("ba"), box()).session(), 1, 0) as MoveResult.Moved
        assertEquals(0, result.completed)
        assertEquals(RejectReason.SOURCE_COMPLETE, validator.pickUpProblem(result.session.state, 0))
        assertFalse(result.session.state.isSolved)
    }

    @Test fun `solved when all items are in complete containers`() {
        val done = board(box("aaa"), box("a"), box()).session().play(1, 0)
        assertTrue(done.state.isSolved)
        assertFalse(board(box("aa"), box("aa")).isSolved)
    }

    @Test fun `completing containers opens locked ones and undo closes them again`() {
        val start = board(box("aaa"), box("ba"), box("b", lock = 1)).session()
        val moved = controller.move(start, 1, 0) as MoveResult.Moved
        assertEquals(listOf(2), moved.unlocked)
        assertFalse(moved.session.state.isLocked(moved.session.state.containers[2]))
        val undone = controller.undo(moved.session)
        assertTrue(undone.state.isLocked(undone.state.containers[2]))
    }

    @Test fun `hidden items are revealed when exposed`() {
        val next = board(box("CBa"), box("a")).session().play(0, 1)
        assertEquals(listOf("Cb", "aa"), next.state.text())
    }

    @Test fun `completing over hidden items reveals the whole container`() {
        val next = board(box("AAa"), box("ba")).session().play(1, 0)
        assertEquals("aaaa", next.state.text()[0])
    }

    @Test fun `undo restores the board and refunds the move`() {
        val start = board(box("abb"), box("b"), box()).session()
        val played = start.play(0, 1).play(0, 2)
        val back = controller.undo(controller.undo(played))
        assertEquals(start, back)
        assertSame(start, controller.undo(start))
    }

    @Test fun `undo works across an added container`() {
        val start = board(box("ab"), box("b"), box("aba")).session()
        val played = controller.addContainer(start.play(0, 1)).play(2, 3)
        assertEquals(listOf("a", "bb", "ab", "a"), played.state.text())
        assertEquals(listOf("ab", "b", "aba", ""), controller.undo(controller.undo(played)).state.text())
    }

    @Test fun `restart resets the board but keeps purchased containers`() {
        val level = LevelConfig(1, 1, 4, 3, listOf(ContainerConfig(4, listOf(0, 1)), ContainerConfig(4)))
        val played = controller.addContainer(level.newSession().play(0, 1))
        val fresh = controller.restart(played, level)
        assertEquals(listOf("ab", "", ""), fresh.state.text())
        assertEquals(0, fresh.state.moves)
        assertFalse(fresh.canUndo)
    }

    @Test fun `session survives serialization`() {
        val session = board(box("ABa", lock = 0), box("a"), box(lock = 2), box(only = 'b')).session().play(0, 1)
        val json = Json.encodeToString(GameSession.serializer(), session)
        assertEquals(session, Json.decodeFromString(GameSession.serializer(), json))
    }

    @Test fun `item ids stay unique and stable`() {
        val start = board(box("abb"), box("b"), box())
        val ids = { s: GameState -> s.containers.flatMap { c -> c.items.map { it.id } }.sorted() }
        assertEquals(ids(start), ids(start.session().play(0, 1).play(0, 2).state))
        assertNull(start.containers[2].top)
    }
}
