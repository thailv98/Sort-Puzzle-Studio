package com.sortpuzzle.engine

enum class RejectReason {
    SAME_CONTAINER, SOURCE_EMPTY, SOURCE_LOCKED, SOURCE_COMPLETE,
    TARGET_LOCKED, TARGET_FULL, TARGET_OUTPUT_ONLY, TARGET_WRONG_LABEL, MISMATCH,
}

sealed interface MoveCheck {
    data class Legal(val count: Int) : MoveCheck
    data class Rejected(val reason: RejectReason) : MoveCheck
}

data class Move(val from: Int, val to: Int)

/** Decides whether a move is legal. Indices refer to positions in [GameState.containers]. */
class MoveValidator(private val rule: SortingRule) {

    /** Why nothing can be lifted from [from], or null when it can be picked up. */
    fun pickUpProblem(state: GameState, from: Int): RejectReason? {
        val source = state.containers[from]
        return when {
            state.isLocked(source) -> RejectReason.SOURCE_LOCKED
            source.isEmpty -> RejectReason.SOURCE_EMPTY
            state.isComplete(source) -> RejectReason.SOURCE_COMPLETE
            else -> null
        }
    }

    fun liftableCount(state: GameState, from: Int): Int =
        if (pickUpProblem(state, from) != null) 0 else rule.liftableCount(state.containers[from])

    fun check(state: GameState, from: Int, to: Int): MoveCheck {
        if (from == to) return MoveCheck.Rejected(RejectReason.SAME_CONTAINER)
        pickUpProblem(state, from)?.let { return MoveCheck.Rejected(it) }
        val source = state.containers[from]
        val target = state.containers[to]
        val item = source.items.last()
        val problem = when {
            state.isLocked(target) -> RejectReason.TARGET_LOCKED
            target.outputOnly -> RejectReason.TARGET_OUTPUT_ONLY
            target.isFull -> RejectReason.TARGET_FULL
            target.accepts != null && target.accepts != item.type -> RejectReason.TARGET_WRONG_LABEL
            !target.isEmpty && !rule.canStack(item, target) -> RejectReason.MISMATCH
            else -> null
        }
        return if (problem != null) MoveCheck.Rejected(problem)
        else MoveCheck.Legal(minOf(rule.liftableCount(source), target.freeSpace))
    }

    fun legalMoves(state: GameState): List<Move> = buildList {
        for (from in state.containers.indices) {
            if (pickUpProblem(state, from) != null) continue
            for (to in state.containers.indices) {
                if (check(state, from, to) is MoveCheck.Legal) add(Move(from, to))
            }
        }
    }

    /**
     * True when the player can still do something useful. Shifting a one-kind stack into an equal
     * empty container is legal but changes nothing, so it does not count.
     */
    fun hasUsefulMove(state: GameState): Boolean = legalMoves(state).any { !isPointless(state, it) }

    internal fun isPointless(state: GameState, move: Move): Boolean {
        val source = state.containers[move.from]
        val target = state.containers[move.to]
        return target.isEmpty && target.capacity == source.capacity && source.accepts == null &&
            !source.outputOnly && target.accepts == null && rule.liftableCount(source) == source.items.size
    }
}
