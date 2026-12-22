package com.sortpuzzle.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveValidatorTest {
    private fun reason(state: GameState, from: Int, to: Int) =
        (validator.check(state, from, to) as MoveCheck.Rejected).reason

    @Test fun `matching group moves together into free space`() {
        assertEquals(MoveCheck.Legal(2), validator.check(board(box("abb"), box("ab")), 0, 1))
    }

    @Test fun `group is limited by the target's free space`() {
        assertEquals(MoveCheck.Legal(1), validator.check(board(box("bbb"), box("aab")), 0, 1))
        assertEquals(MoveCheck.Legal(2), validator.check(board(box("abbb"), box(cap = 2)), 0, 1))
    }

    @Test fun `any item may enter an empty container`() {
        assertEquals(MoveCheck.Legal(1), validator.check(board(box("ab"), box()), 0, 1))
    }

    @Test fun `illegal moves report why`() {
        val state = board(
            box("ab"), box("ba"), box("aabb"), box(), box("cccc"),
            box("b", lock = 2), box(only = 'a'), box("cab", out = true),
        )
        assertEquals(RejectReason.SAME_CONTAINER, reason(state, 0, 0))
        assertEquals(RejectReason.MISMATCH, reason(state, 0, 1))
        assertEquals(RejectReason.TARGET_FULL, reason(state, 0, 2))
        assertEquals(RejectReason.SOURCE_EMPTY, reason(state, 3, 0))
        assertEquals(RejectReason.SOURCE_COMPLETE, reason(state, 4, 3))
        assertEquals(RejectReason.TARGET_LOCKED, reason(state, 0, 5))
        assertEquals(RejectReason.SOURCE_LOCKED, reason(state, 5, 0))
        assertEquals(RejectReason.TARGET_WRONG_LABEL, reason(state, 0, 6))
        assertEquals(RejectReason.TARGET_OUTPUT_ONLY, reason(state, 0, 7))
    }

    @Test fun `special containers allow what they are meant for`() {
        val state = board(box("ba"), box(only = 'a'), box("ca", out = true))
        assertTrue(validator.check(state, 0, 1) is MoveCheck.Legal)
        assertTrue(validator.check(state, 2, 1) is MoveCheck.Legal)
    }

    @Test fun `hidden items do not join the lifted group`() {
        assertEquals(1, validator.liftableCount(board(box("aBb")), 0))
    }

    @Test fun `single item rule lifts one at a time`() {
        val single = MoveValidator(MatchingTopRule(moveGroups = false))
        assertEquals(MoveCheck.Legal(1), single.check(board(box("abb"), box()), 0, 1))
    }

    @Test fun `shifting a uniform stack to an equal empty container is not useful`() {
        assertFalse(validator.hasUsefulMove(board(box("aa"), box())))
        assertTrue(validator.hasUsefulMove(board(box("ab"), box())))
        assertTrue(validator.hasUsefulMove(board(box("aa", cap = 2), box())))
        assertFalse(validator.hasUsefulMove(board(box("abab"), box("baba"))))
    }
}
