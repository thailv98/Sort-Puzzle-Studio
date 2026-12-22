package com.sortpuzzle.studio.data

import com.sortpuzzle.engine.ScoreCalculator

data class WinSummary(
    val stars: Int,
    val points: Int,
    val moves: Int,
    val coins: Int,
    val isBest: Boolean,
)

data class Reward(val coins: Int = 0, val boosters: Map<Booster, Int> = emptyMap())

/** Pure rules for everything the player earns and spends. */
object Economy {
    val boosterPrices: Map<Booster, Int> =
        mapOf(Booster.HINT to 30, Booster.SHUFFLE to 50, Booster.EXTRA_CONTAINER to 80)

    private const val REPLAY_COINS = 3
    private const val COINS_PER_NEW_STAR = 5

    fun grant(progress: PlayerProgress, reward: Reward): PlayerProgress = progress.copy(
        coins = progress.coins + reward.coins,
        boosters = Booster.entries.associateWith { progress.boosterCount(it) + (reward.boosters[it] ?: 0) },
    )

    /** Returns null when the player has none left. */
    fun consume(progress: PlayerProgress, booster: Booster): PlayerProgress? {
        val count = progress.boosterCount(booster)
        if (count <= 0) return null
        return progress.copy(
            boosters = progress.boosters + (booster to count - 1),
            stats = progress.stats.copy(boostersUsed = progress.stats.boostersUsed + 1),
        )
    }

    /** Returns null when the player cannot afford it. */
    fun buy(progress: PlayerProgress, booster: Booster): PlayerProgress? {
        val price = boosterPrices.getValue(booster)
        if (progress.coins < price) return null
        return grant(progress.copy(coins = progress.coins - price), Reward(boosters = mapOf(booster to 1)))
    }

    /**
     * Records a finished level. The full coin reward is paid once; replays pay for newly earned
     * stars plus a token amount, so easy levels cannot be farmed.
     */
    fun recordWin(progress: PlayerProgress, levelId: Int, moves: Int, par: Int): Pair<PlayerProgress, WinSummary> {
        val score = ScoreCalculator.score(moves, par)
        val previous = progress.results[levelId]
        val coins = if (previous == null) score.coins
        else REPLAY_COINS + (score.stars - previous.stars).coerceAtLeast(0) * COINS_PER_NEW_STAR
        val best = LevelResult(
            stars = maxOf(score.stars, previous?.stars ?: 0),
            bestMoves = minOf(moves, previous?.bestMoves ?: Int.MAX_VALUE),
            bestPoints = maxOf(score.points, previous?.bestPoints ?: 0),
        )
        val updated = progress.copy(
            results = progress.results + (levelId to best),
            coins = progress.coins + coins,
            stats = progress.stats.copy(wins = progress.stats.wins + 1),
            winsSinceInterstitial = progress.winsSinceInterstitial + 1,
            session = null,
        )
        return updated to WinSummary(score.stars, score.points, moves, coins, previous != null && score.points > previous.bestPoints)
    }
}
