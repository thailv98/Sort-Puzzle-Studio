package com.sortpuzzle.engine

import kotlinx.serialization.Serializable

/** A performed move; enough to reverse it. */
@Serializable
data class MoveRecord(val from: Int, val to: Int, val count: Int)

/** A game in progress: the board plus the history needed for undo. Safe to persist at any time. */
@Serializable
data class GameSession(
    val levelId: Int,
    val state: GameState,
    val history: List<MoveRecord> = emptyList(),
    val extraContainers: Int = 0,
) {
    val canUndo: Boolean get() = history.isNotEmpty()
}

sealed interface MoveResult {
    data class Moved(
        val session: GameSession,
        val record: MoveRecord,
        /** Index of the container this move finished, if any. */
        val completed: Int?,
        val unlocked: List<Int>,
    ) : MoveResult

    data class Rejected(val reason: RejectReason) : MoveResult
}

/** Applies player actions to a [GameSession]. Stateless: every call returns a new session. */
class MoveController(val validator: MoveValidator) {

    fun move(session: GameSession, from: Int, to: Int): MoveResult {
        val before = session.state
        val count = when (val check = validator.check(before, from, to)) {
            is MoveCheck.Rejected -> return MoveResult.Rejected(check.reason)
            is MoveCheck.Legal -> check.count
        }
        val after = before.transfer(from, to, count).copy(moves = before.moves + 1)
        val record = MoveRecord(from, to, count)
        return MoveResult.Moved(
            session = session.copy(state = after, history = session.history + record),
            record = record,
            completed = to.takeIf { after.isComplete(after.containers[to]) },
            unlocked = after.containers.indices.filter {
                before.isLocked(before.containers[it]) && !after.isLocked(after.containers[it])
            },
        )
    }

    /** Reverts the last move and refunds it. Items revealed by the move stay revealed. */
    fun undo(session: GameSession): GameSession {
        val last = session.history.lastOrNull() ?: return session
        val reverted = session.state.transfer(last.to, last.from, last.count)
        return session.copy(
            state = reverted.copy(moves = (session.state.moves - 1).coerceAtLeast(0)),
            history = session.history.dropLast(1),
        )
    }

    /** Appends an empty container, leaving existing indices (and therefore the history) intact. */
    fun addContainer(session: GameSession): GameSession {
        val state = session.state
        val extra = Container(id = state.containers.maxOf { it.id } + 1, capacity = state.setSize)
        return session.copy(
            state = state.copy(containers = state.containers + extra),
            extraContainers = session.extraContainers + 1,
        )
    }

    /** Starts [level] again. Extra containers were paid for, so they are kept. */
    fun restart(session: GameSession, level: LevelConfig): GameSession {
        var fresh = level.newSession()
        repeat(session.extraContainers) { fresh = addContainer(fresh) }
        return fresh
    }

    /** Replaces the board after a shuffle. Old moves no longer apply, so undo history is dropped. */
    fun replaceBoard(session: GameSession, state: GameState): GameSession =
        session.copy(state = state, history = emptyList())
}
