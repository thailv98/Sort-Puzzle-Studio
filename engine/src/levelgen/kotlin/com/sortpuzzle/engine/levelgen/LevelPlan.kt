package com.sortpuzzle.engine.levelgen

/**
 * What a level should contain, before any item is dealt. This table is the difficulty curve: edit
 * it (and run `./gradlew :engine:generateLevels`) to redesign the campaign.
 */
data class LevelPlan(
    val id: Int,
    val world: Int,
    val sets: Int,
    val setSize: Int,
    /** How many item types may appear; later worlds unlock more of the catalogue. */
    val typePool: Int,
    val emptyContainers: Int = 2,
    /** Capacities of additional small empty containers. */
    val smallContainers: List<Int> = emptyList(),
    /** Number of filled containers whose lower items start hidden. */
    val hiddenContainers: Int = 0,
    /** Unlock thresholds of additional locked empty containers. */
    val lockedContainers: List<Int> = emptyList(),
    val labelledContainers: Int = 0,
    val outputOnlyContainers: Int = 0,
    /** 0..1: how hard a deal to pick among the solvable candidates. */
    val challenge: Double,
)

const val LEVEL_COUNT = 100

fun planFor(id: Int): LevelPlan {
    val slot = (id - 1) % 10
    // Every tenth level is a peak, the one after it a breather.
    val challenge = when (slot) {
        0 -> 0.1
        9 -> 0.95
        else -> 0.25 + slot * 0.07
    }
    val swing = when (slot) {
        0 -> -1
        9 -> 1
        else -> 0
    }
    fun plan(world: Int, sets: Int, pool: Int, setSize: Int = 4) =
        LevelPlan(id, world, sets, setSize, pool, challenge = challenge)

    return when (id) {
        // World 1 - learn to sort.
        1 -> plan(1, sets = 2, pool = 2, setSize = 3).copy(emptyContainers = 1, challenge = 0.0)
        2 -> plan(1, sets = 2, pool = 3, setSize = 4).copy(emptyContainers = 1, challenge = 0.0)
        in 3..5 -> plan(1, sets = 3, pool = 5)
        in 6..10 -> plan(1, sets = 4, pool = 6)
        in 11..20 -> plan(1, sets = 5 + swing, pool = 8)
            .copy(hiddenContainers = if (id == 11 || id % 3 == 0) 3 else 0)
        in 21..33 -> plan(1, sets = 6 + swing.coerceAtMost(0), pool = 8).let {
            // A small basket replaces one of the two free ones.
            if (id == 21 || id % 2 == 0) it.copy(emptyContainers = 1, smallContainers = listOf(2, 2))
            else it.copy(hiddenContainers = if (id % 3 == 0) 4 else 0)
        }

        // World 2 - baskets with rules.
        in 34..44 -> plan(2, sets = 6 + swing.coerceAtLeast(0), pool = 11).let {
            when {
                id == 34 || id % 2 == 0 -> it.copy(emptyContainers = 1, smallContainers = listOf(2), lockedContainers = listOf(1))
                id % 3 == 0 -> it.copy(hiddenContainers = 5)
                else -> it
            }
        }
        in 45..66 -> plan(2, sets = 7 + swing, pool = 12).let {
            when {
                id == 45 || id % 3 == 0 -> it.copy(emptyContainers = 1, smallContainers = listOf(2), labelledContainers = 1)
                id % 3 == 1 -> it.copy(emptyContainers = 1, smallContainers = listOf(3), lockedContainers = listOf(2))
                else -> it.copy(hiddenContainers = 6)
            }
        }

        // World 3 - everything at once, then taller stacks.
        in 67..79 -> plan(3, sets = 8 + swing, pool = 15).let {
            when {
                id == 67 || id % 2 == 1 -> it.copy(outputOnlyContainers = 1)
                id % 4 == 0 -> it.copy(emptyContainers = 1, smallContainers = listOf(2), lockedContainers = listOf(1), hiddenContainers = 4)
                else -> it.copy(emptyContainers = 1, smallContainers = listOf(3), labelledContainers = 1)
            }
        }
        in 80..100 -> {
            val tall = id % 3 == 0
            plan(3, sets = (if (tall) 7 else 9) + swing.coerceAtMost(if (tall) 1 else 0), pool = 15, setSize = if (tall) 5 else 4).let {
                when (id % 4) {
                    0 -> it.copy(outputOnlyContainers = 1, smallContainers = listOf(2), hiddenContainers = 4)
                    1 -> it.copy(emptyContainers = 1, smallContainers = listOf(3), labelledContainers = 1, hiddenContainers = 3)
                    2 -> it.copy(emptyContainers = 1, smallContainers = listOf(2, 2), lockedContainers = listOf(2))
                    else -> it.copy(outputOnlyContainers = 1, lockedContainers = listOf(3), hiddenContainers = 6)
                }
            }
        }
        else -> error("No plan for level $id")
    }
}
