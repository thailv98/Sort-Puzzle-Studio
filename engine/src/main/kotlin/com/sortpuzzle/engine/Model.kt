package com.sortpuzzle.engine

import kotlinx.serialization.Serializable

/**
 * One piece on the board. [type] is an index into the game's item catalogue, so the engine never
 * knows whether it is sorting fruit, gems or candy. [id] is unique per level and only matters to
 * the UI, which uses it to animate a piece from one container to another.
 */
@Serializable
data class SortItem(val id: Int, val type: Int, val hidden: Boolean = false)

/**
 * A stack of items; the last element of [items] is the top.
 *
 * @property unlockAfter number of completed containers needed before this one can be used (0 = open).
 * @property accepts when set, only this item type may be placed here.
 * @property outputOnly items may be taken out, but nothing may be put in.
 */
@Serializable
data class Container(
    val id: Int,
    val capacity: Int,
    val items: List<SortItem> = emptyList(),
    val unlockAfter: Int = 0,
    val accepts: Int? = null,
    val outputOnly: Boolean = false,
) {
    val isEmpty: Boolean get() = items.isEmpty()
    val isFull: Boolean get() = items.size >= capacity
    val freeSpace: Int get() = capacity - items.size
    val top: SortItem? get() = items.lastOrNull()

    /** True when there is at least one item and all of them share a type. */
    val isUniform: Boolean
        get() {
            val first = items.firstOrNull()?.type ?: return false
            return items.all { it.type == first }
        }
}

/** Immutable snapshot of the board. [setSize] is how many equal items form a finished container. */
@Serializable
data class GameState(
    val setSize: Int,
    val containers: List<Container>,
    val moves: Int = 0,
) {
    fun isComplete(container: Container): Boolean =
        container.items.size == setSize && container.isUniform

    val completedCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) { containers.count(::isComplete) }

    fun isLocked(container: Container): Boolean =
        container.unlockAfter > 0 && completedCount < container.unlockAfter

    /** Solved when every item sits in a completed container. */
    val isSolved: Boolean get() = containers.all { it.isEmpty || isComplete(it) }

    /**
     * Moves [count] items without checking any rule and without touching [moves]. Newly exposed or
     * completed items are revealed. Callers are expected to have consulted a [MoveValidator].
     */
    internal fun transfer(from: Int, to: Int, count: Int): GameState {
        val source = containers[from]
        val target = containers[to]
        val split = source.items.size - count
        val updated = containers.toMutableList()
        updated[from] = source.copy(items = source.items.subList(0, split).toList()).revealed()
        updated[to] = target.copy(items = target.items + source.items.subList(split, source.items.size)).revealed()
        return copy(containers = updated)
    }

    private fun Container.revealed(): Container {
        if (items.none { it.hidden }) return this
        if (isComplete(this)) return copy(items = items.map { it.copy(hidden = false) })
        if (!items.last().hidden) return this
        return copy(items = items.dropLast(1) + items.last().copy(hidden = false))
    }
}
