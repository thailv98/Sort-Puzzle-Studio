package com.sortpuzzle.engine

import java.util.PriorityQueue

sealed interface SolveResult {
    data class Solved(val moves: List<Move>) : SolveResult
    /** The whole reachable space was explored without finding a solution. */
    data object Unsolvable : SolveResult
    /** The node budget ran out first. */
    data object Unknown : SolveResult
}

/**
 * Weighted A* over board states, using the very same [MoveValidator] as the player, so a level the
 * solver can finish is by construction finishable in the game.
 *
 * The heuristic is the number of runs of equal items minus the number of finished runs needed. One
 * move merges at most one run away, so with [weight] = 1 the first solution found is optimal.
 */
class Solver(
    private val validator: MoveValidator,
    private val nodeBudget: Int = 60_000,
    private val weight: Int = 1,
) {
    private class Node(val state: GameState, val parent: Node?, val move: Move?, val depth: Int, val score: Int)

    fun solve(start: GameState): SolveResult {
        val sets = start.containers.sumOf { it.items.size } / start.setSize
        val open = PriorityQueue<Node>(compareBy<Node> { it.score }.thenByDescending { it.depth })
        val bestDepth = HashMap<BoardKey, Int>()
        open += Node(start, null, null, 0, 0)
        bestDepth[BoardKey(start)] = 0
        var expanded = 0

        while (true) {
            val node = open.poll() ?: return SolveResult.Unsolvable
            if (node.state.isSolved) return SolveResult.Solved(node.path())
            if (node.depth > bestDepth.getValue(BoardKey(node.state))) continue
            if (++expanded > nodeBudget || Thread.currentThread().isInterrupted) return SolveResult.Unknown

            for (move in validator.legalMoves(node.state)) {
                if (validator.isPointless(node.state, move)) continue
                val count = (validator.check(node.state, move.from, move.to) as MoveCheck.Legal).count
                val next = node.state.transfer(move.from, move.to, count)
                val depth = node.depth + 1
                val key = BoardKey(next)
                val known = bestDepth[key]
                if (known != null && known <= depth) continue
                bestDepth[key] = depth
                open += Node(next, node, move, depth, depth + weight * (runs(next) - sets))
            }
        }
    }

    private fun Node.path(): List<Move> =
        generateSequence(this) { it.parent }.mapNotNull { it.move }.toList().asReversed()

    private fun runs(state: GameState): Int = state.containers.sumOf { c ->
        c.items.indices.count { it == 0 || c.items[it].type != c.items[it - 1].type }
    }
}

/**
 * Order-independent fingerprint of a board: containers that differ only in position are
 * interchangeable. Each container packs into one Long (max 7 items, 30 item types).
 */
private class BoardKey(state: GameState) {
    private val packed: LongArray = LongArray(state.containers.size)
    private val hash: Int

    init {
        val completed = state.completedCount
        state.containers.forEachIndexed { i, c ->
            var bits = c.capacity.toLong()
            bits = bits shl 1 or (if (c.outputOnly) 1L else 0L)
            bits = bits shl 5 or ((c.accepts ?: -1) + 1).toLong()
            bits = bits shl 4 or (if (c.unlockAfter > completed) c.unlockAfter else 0).toLong()
            for (item in c.items) {
                bits = bits shl 6 or ((item.type + 1).toLong() shl 1) or (if (item.hidden) 1L else 0L)
            }
            // Shorter stacks would otherwise collide with longer ones that start with zero bits.
            packed[i] = bits shl 3 or c.items.size.toLong()
        }
        packed.sort()
        hash = packed.contentHashCode()
    }

    override fun hashCode(): Int = hash
    override fun equals(other: Any?): Boolean = other is BoardKey && packed.contentEquals(other.packed)
}
