package com.sortpuzzle.studio.data

import com.sortpuzzle.engine.GameSession
import com.sortpuzzle.engine.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyTest {
    private val empty = PlayerProgress(coins = 0, boosters = emptyMap())

    @Test fun `first win pays in full and replays do not`() {
        val (first, summary) = Economy.recordWin(empty, 1, moves = 30, par = 10)
        assertEquals(1, summary.stars)
        assertEquals(15, summary.coins)
        assertFalse(summary.isBest)
        val (same, again) = Economy.recordWin(first, 1, moves = 30, par = 10)
        assertEquals(3, again.coins)
        assertEquals(18, same.coins)
        val (_, better) = Economy.recordWin(first, 1, moves = 10, par = 10)
        assertEquals(13, better.coins)
        assertTrue(better.isBest)
    }

    @Test fun `a worse replay keeps the best result`() {
        val (best, _) = Economy.recordWin(empty, 1, 10, 10)
        val (after, _) = Economy.recordWin(best, 1, 40, 10)
        assertEquals(best.results, after.results)
        assertEquals(2, after.stats.wins)
    }

    @Test fun `winning clears the saved board`() {
        val playing = empty.copy(session = GameSession(1, GameState(4, emptyList())))
        assertNull(Economy.recordWin(playing, 1, 10, 10).first.session)
    }

    @Test fun `boosters need stock and coins`() {
        assertNull(Economy.consume(empty, Booster.HINT))
        assertNull(Economy.buy(empty.copy(coins = 29), Booster.HINT))
        val bought = Economy.buy(empty.copy(coins = 30), Booster.HINT)!!
        assertEquals(0, bought.coins)
        assertEquals(1, bought.boosterCount(Booster.HINT))
        val used = Economy.consume(bought, Booster.HINT)!!
        assertEquals(0, used.boosterCount(Booster.HINT))
        assertEquals(1, used.stats.boostersUsed)
    }
}

class DailyRewardsTest {
    private val start = PlayerProgress(coins = 0, boosters = emptyMap())

    @Test fun `a full week pays every reward once and then starts over`() {
        var p = start
        for (day in 100L..106L) {
            assertEquals((day - 100).toInt(), DailyRewards.status(p.daily, day).dayIndex)
            p = DailyRewards.claim(p, day)!!
            assertNull(DailyRewards.claim(p, day))
        }
        assertEquals(30 + 50 + 80 + 150, p.coins)
        assertEquals(2, p.boosterCount(Booster.HINT))
        assertEquals(7, DailyRewards.status(p.daily, 106).collected)
        assertEquals(DailyRewards.Status(0, true, 0), DailyRewards.status(p.daily, 107))
    }

    @Test fun `missing a day restarts the cycle`() {
        val p = DailyRewards.claim(DailyRewards.claim(start, 10)!!, 11)!!
        assertEquals(2, DailyRewards.status(p.daily, 12).dayIndex)
        assertEquals(0, DailyRewards.status(p.daily, 13).dayIndex)
        assertEquals(1, DailyRewards.claim(p, 13)!!.daily.streak)
    }

    @Test fun `turning the clock back gives nothing`() {
        val p = DailyRewards.claim(start, 50)!!
        assertFalse(DailyRewards.status(p.daily, 49).canClaim)
        assertNull(DailyRewards.claim(p, 40))
    }

    @Test fun `premium doubles gifts`() {
        val p = DailyRewards.claim(start.copy(entitlements = Entitlements(premium = true)), 1)!!
        assertEquals(60, p.coins)
    }
}

class AchievementsTest {
    @Test fun `each achievement pays exactly once and only when reached`() {
        val fresh = PlayerProgress(coins = 0)
        assertNull(Achievements.claim(fresh, "first_win"))
        val won = Economy.recordWin(fresh, 1, 5, 5).first
        assertEquals(1, Achievements.claimableCount(won))
        val claimed = Achievements.claim(won, "first_win")!!
        assertEquals(won.coins + 20, claimed.coins)
        assertNull(Achievements.claim(claimed, "first_win"))
        assertNull(Achievements.claim(claimed, "unknown"))
    }

    @Test fun `everything is reachable in a perfect campaign`() {
        val all = PlayerProgress(
            results = (1..100).associateWith { LevelResult(3, 5, 1500) },
            stats = Stats(moves = 1000, containersCompleted = 500, wins = 100, boostersUsed = 10, dailyClaims = 7),
        )
        assertEquals(Achievements.all.size, Achievements.claimableCount(all))
        assertEquals(Achievements.all.size, Achievements.all.map { it.id }.toSet().size)
    }
}
