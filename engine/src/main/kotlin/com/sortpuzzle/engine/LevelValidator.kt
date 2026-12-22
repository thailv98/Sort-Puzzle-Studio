package com.sortpuzzle.engine

sealed interface LevelReport {
    data class Valid(val solution: List<Move>) : LevelReport
    data class Invalid(val problems: List<String>) : LevelReport
}

/** Checks that a level is well formed and can be finished without boosters. */
class LevelValidator(private val validator: MoveValidator, private val nodeBudget: Int = 200_000) {

    fun structuralProblems(level: LevelConfig): List<String> = buildList {
        val state = level.initialState()
        if (level.setSize !in 2..MAX_CAPACITY) add("set size ${level.setSize} out of range")
        if (level.par <= 0) add("par must be positive")
        level.containers.forEachIndexed { i, c ->
            if (c.capacity !in 1..level.setSize) add("container $i: capacity ${c.capacity} out of range")
            if (c.items.size > c.capacity) add("container $i: overfilled")
            if (c.hidden < 0 || (c.items.isNotEmpty() && c.hidden >= c.items.size)) add("container $i: top item must be visible")
            if (c.accepts != null && c.items.any { it != c.accepts }) add("container $i: content contradicts its label")
            if (c.outputOnly && c.items.isEmpty()) add("container $i: output-only container is useless when empty")
        }
        level.containers.flatMap { it.items }.groupingBy { it }.eachCount().forEach { (type, count) ->
            if (type !in 0 until MAX_TYPES) add("item type $type out of range")
            if (count % level.setSize != 0) add("item type $type appears $count times, not a multiple of ${level.setSize}")
        }
        if (state.completedCount > 0) add("starts with a completed container")
        if (state.isSolved) add("starts solved")
    }

    fun validate(level: LevelConfig): LevelReport {
        val problems = structuralProblems(level)
        if (problems.isNotEmpty()) return LevelReport.Invalid(problems)
        return when (val result = Solver(validator, nodeBudget, weight = 3).solve(level.initialState())) {
            is SolveResult.Solved -> LevelReport.Valid(result.moves)
            SolveResult.Unsolvable -> LevelReport.Invalid(listOf("unsolvable"))
            SolveResult.Unknown -> LevelReport.Invalid(listOf("no solution within $nodeBudget nodes"))
        }
    }

    companion object {
        const val MAX_CAPACITY = 7
        const val MAX_TYPES = 30
    }
}
