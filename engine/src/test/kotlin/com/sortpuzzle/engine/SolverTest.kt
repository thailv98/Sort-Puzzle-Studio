package com.sortpuzzle.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SolverTest {

    @Test fun `detects boards without a solution`() {
        assertEquals(SolveResult.Unsolvable, Solver(validator).solve(board(box("abab"), box("baba"))))
    }

    @Test fun `gives up at the node budget`() {
        val level = shippedLevels().last()
        assertEquals(SolveResult.Unknown, Solver(validator, nodeBudget = 2).solve(level.initialState()))
    }

    /** Compares A* with a plain breadth-first search that shares none of its shortcuts. */
    @Test fun `weight one finds the shortest solution`() {
        val random = Random(7)
        var solvable = 0
        repeat(40) {
            val items = "aaabbbccc".toList().shuffled(random).joinToString("").chunked(3)
            val state = board(*items.map { box(it, cap = 3) }.toTypedArray(), box(cap = 3), box(cap = 2), setSize = 3)
            val expected = bfs(state)
            when (val result = Solver(validator).solve(state)) {
                is SolveResult.Solved -> { assertEquals(expected, result.moves.size); solvable++ }
                else -> assertNull(expected)
            }
        }
        assertTrue(solvable > 10)
    }

    private fun bfs(start: GameState): Int? {
        var frontier = listOf(start)
        val seen = hashSetOf(start.text())
        var depth = 0
        while (frontier.isNotEmpty()) {
            if (frontier.any { it.isSolved }) return depth
            frontier = frontier.flatMap { s ->
                validator.legalMoves(s).map { m -> s.session().play(m.from, m.to).state }
            }.filter { seen.add(it.text()) }
            depth++
        }
        return null
    }

    @Test fun `hint leads to a finished board and names dead ends`() {
        val hints = HintProvider(validator)
        var session = shippedLevels()[9].newSession()
        var steps = 0
        while (!session.state.isSolved && steps++ < 200) {
            val move = (hints.hint(session.state) as HintResult.Suggestion).move
            session = session.play(move.from, move.to)
        }
        assertTrue(session.state.isSolved)
        assertEquals(HintResult.DeadEnd, hints.hint(board(box("abab"), box("baba"))))
    }

    @Test fun `shuffle keeps the items and yields a solvable board`() {
        val shuffler = Shuffler(validator)
        shippedLevels().filter { it.id % 9 == 0 }.forEach { level ->
            val before = level.initialState()
            val after = shuffler.shuffle(before, Random(level.id))
            assertNotNull("level ${level.id}", after)
            after!!
            val types = { s: GameState -> s.containers.flatMap { c -> c.items.map { it.type } }.sorted() }
            assertEquals(types(before), types(after))
            assertEquals(before.containers.map { it.items.size }, after.containers.map { it.items.size })
            assertTrue(after.containers.all { it.isEmpty || !it.top!!.hidden })
            assertTrue(Solver(validator, weight = 4).solve(after) is SolveResult.Solved)
        }
    }

    @Test fun `shuffle leaves complete, locked and labelled containers alone`() {
        val before = board(box("aaaa"), box("bc", lock = 2), box("d", only = 'd'), box("bcdb"), box("cbdc"), box(), box("d"))
        val after = Shuffler(validator).shuffle(before, Random(1))!!
        assertEquals(before.containers.take(3), after.containers.take(3))
    }

    @Test fun `shuffle rescues a dead end when space allows and reports failure otherwise`() {
        val shuffler = Shuffler(validator)
        assertNull(shuffler.shuffle(board(box("aaaa"), box("bb"), box("bb")), Random(1)))
        assertNotNull(shuffler.shuffle(board(box("abab"), box("bcac"), box("cbca"), box(cap = 2)), Random(1)))
    }
}
