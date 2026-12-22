package com.sortpuzzle.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

fun shippedLevels(): List<LevelConfig> =
    LevelPack.parse(File("../app/src/main/assets/levels/levels.json").readText()).levels

/** Verifies the campaign exactly as shipped. */
class LevelPackTest {
    private val levels = shippedLevels()
    private val manager = LevelManager(LevelPack(levels))

    @Test fun `has 100 consecutive levels in three contiguous worlds`() {
        assertEquals((1..100).toList(), levels.map { it.id })
        assertEquals(levels.map { it.world }, levels.map { it.world }.sorted())
        assertEquals(setOf(1, 2, 3), levels.map { it.world }.toSet())
    }

    /** Replays every solution through the same controller the UI uses. */
    @Test fun `every level can be finished without boosters`() {
        val levelValidator = LevelValidator(validator)
        val failures = levels.mapNotNull { level ->
            when (val report = levelValidator.validate(level)) {
                is LevelReport.Invalid -> "${level.id}: ${report.problems}"
                is LevelReport.Valid -> {
                    val end = report.solution.fold(level.newSession()) { s, m -> s.play(m.from, m.to) }
                    if (end.state.isSolved) null else "${level.id}: solution does not finish the level"
                }
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test fun `par is achievable so three stars are always possible`() {
        val failures = levels.filter { level ->
            val best = listOf(1 to 20_000, 2 to 20_000, 4 to 20_000).firstNotNullOf { (weight, budget) ->
                Solver(validator, budget, weight).solve(level.initialState()) as? SolveResult.Solved
            }
            ScoreCalculator.stars(best.moves.size, level.par) != 3 || best.moves.size > level.par
        }
        assertEquals(emptyList<Int>(), failures.map { it.id })
    }

    @Test fun `boards are unique`() {
        assertEquals(100, levels.map { it.containers }.distinct().size)
    }

    @Test fun `difficulty rises from block to block`() {
        val average = levels.chunked(20) { block -> block.map { it.par }.average() }
        assertEquals(average.sorted(), average)
    }

    @Test fun `every mechanic and all 15 item types appear`() {
        assertEquals(Mechanic.entries.toSet(), manager.mechanicIntroductions.keys)
        assertEquals((0..14).toSet(), levels.flatMap { it.itemTypes }.toSet())
    }

    @Test fun `mechanics are introduced one at a time`() {
        val intros = manager.mechanicIntroductions.values
        assertEquals(intros.size, intros.toSet().size)
    }

    @Test fun `levels unlock in order`() {
        assertTrue(manager.isUnlocked(1, emptySet()))
        assertFalse(manager.isUnlocked(2, emptySet()))
        assertTrue(manager.isUnlocked(2, setOf(1)))
        assertFalse(manager.isUnlocked(101, setOf(100)))
        assertFalse(manager.isWorldUnlocked(2, setOf(1)))
        val lastOfFirst = manager.levelsIn(1).last().id
        assertTrue(manager.isWorldUnlocked(2, (1..lastOfFirst).toSet()))
        assertEquals(3, manager.nextToPlay(setOf(1, 2)).id)
        assertEquals(100, manager.nextToPlay((1..100).toSet()).id)
    }

    @Test fun `validator rejects broken levels`() {
        val v = LevelValidator(validator)
        fun level(vararg c: ContainerConfig) = LevelConfig(1, 1, 4, 5, c.toList())
        assertTrue(v.structuralProblems(level(ContainerConfig(4, listOf(0, 0, 0)))).isNotEmpty())
        assertTrue(v.structuralProblems(level(ContainerConfig(4, listOf(0, 0, 0, 0)))).isNotEmpty())
        assertTrue(v.structuralProblems(level(ContainerConfig(2, listOf(0, 0, 0, 0)))).isNotEmpty())
        assertEquals(
            LevelReport.Invalid(listOf("unsolvable")),
            v.validate(level(ContainerConfig(4, listOf(0, 1, 0, 1)), ContainerConfig(4, listOf(1, 0, 1, 0)))),
        )
    }
}

class ScoreCalculatorTest {
    @Test fun `stars follow the thresholds`() {
        assertEquals(3, ScoreCalculator.stars(20, 20))
        assertEquals(3, ScoreCalculator.stars(25, 20))
        assertEquals(2, ScoreCalculator.stars(26, 20))
        assertEquals(2, ScoreCalculator.stars(35, 20))
        assertEquals(1, ScoreCalculator.stars(36, 20))
        assertEquals(3, ScoreCalculator.stars(5, 3))
    }

    @Test fun `fewer moves never score worse`() {
        val scores = (3..80).map { ScoreCalculator.score(it, 20) }
        assertEquals(scores.map { it.points }.sortedDescending(), scores.map { it.points })
        assertEquals(scores.map { it.coins }.sortedDescending(), scores.map { it.coins })
    }
}
