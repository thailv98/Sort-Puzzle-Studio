package com.sortpuzzle.engine

/**
 * The part of the gameplay that differs between sort games. Everything structural (capacity, locks,
 * labels, output-only containers) is handled by [MoveValidator]; a rule only decides how many items
 * can be lifted together and what may be stacked on what.
 */
interface SortingRule {
    /** Number of items at the top of [source] that travel as one group. */
    fun liftableCount(source: Container): Int

    /** Whether [item] may be stacked on the current top of [target]. [target] is not empty. */
    fun canStack(item: SortItem, target: Container): Boolean
}

/**
 * Items may only be placed on their own kind.
 *
 * @param moveGroups true lifts every matching visible item at once (fruit, liquid); false moves a
 * single item at a time, which makes for longer, more methodical puzzles.
 */
class MatchingTopRule(private val moveGroups: Boolean = true) : SortingRule {
    override fun liftableCount(source: Container): Int {
        val top = source.top ?: return 0
        if (!moveGroups) return 1
        return source.items.asReversed().takeWhile { it.type == top.type && !it.hidden }.size.coerceAtLeast(1)
    }

    override fun canStack(item: SortItem, target: Container): Boolean = target.top?.type == item.type
}
