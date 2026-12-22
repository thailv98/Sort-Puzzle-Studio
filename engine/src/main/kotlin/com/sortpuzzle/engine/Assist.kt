package com.sortpuzzle.engine

import kotlin.random.Random

sealed interface HintResult {
    data class Suggestion(val move: Move) : HintResult
    /** No sequence of moves can finish this board; the player should undo, shuffle or add space. */
    data object DeadEnd : HintResult
    data object NotFound : HintResult
}

class HintProvider(private val validator: MoveValidator) {
    fun hint(state: GameState): HintResult =
        when (val result = Solver(validator, nodeBudget = 25_000, weight = 3).solve(state)) {
            is SolveResult.Solved -> result.moves.firstOrNull()?.let(HintResult::Suggestion) ?: HintResult.NotFound
            SolveResult.Unsolvable -> HintResult.DeadEnd
            // Too complex to decide in time: any useful move is better than no answer.
            SolveResult.Unknown -> validator.legalMoves(state)
                .firstOrNull { !validator.isPointless(state, it) }
                ?.let(HintResult::Suggestion) ?: HintResult.DeadEnd
        }
}

/** Redistributes loose items so that the board is guaranteed to be solvable afterwards. */
class Shuffler(private val validator: MoveValidator) {

    /** Returns the new board, or null when no solvable arrangement was found. */
    fun shuffle(state: GameState, random: Random, attempts: Int = 60): GameState? {
        val loose = state.containers.indices.filter {
            val c = state.containers[it]
            !c.isEmpty && !state.isComplete(c) && !state.isLocked(c) && c.accepts == null
        }
        val pool = loose.flatMap { state.containers[it].items }
        if (loose.size < 2 || pool.distinctBy { it.type }.size < 2) return null
        val solver = Solver(validator, nodeBudget = 3_000, weight = 4)

        repeat(attempts) {
            val items = pool.shuffled(random).iterator()
            val containers = state.containers.toMutableList()
            for (index in loose) {
                val old = containers[index]
                containers[index] = old.copy(items = old.items.map { slot -> items.next().copy(hidden = slot.hidden) })
            }
            val candidate = state.copy(containers = containers)
            val changed = candidate.containers.zip(state.containers).any { (a, b) ->
                a.items.map { it.type } != b.items.map { it.type }
            }
            // A shuffle rearranges the puzzle; it must not finish containers on the player's behalf.
            if (changed && candidate.completedCount == state.completedCount &&
                solver.solve(candidate) is SolveResult.Solved
            ) {
                return candidate
            }
        }
        return null
    }
}
