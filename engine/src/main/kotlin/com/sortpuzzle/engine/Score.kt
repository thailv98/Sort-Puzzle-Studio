package com.sortpuzzle.engine

data class Score(val stars: Int, val points: Int, val coins: Int)

object ScoreCalculator {
    /** Most moves that still earn three stars: par plus a 25% margin (at least two moves). */
    fun threeStarLimit(par: Int): Int = par + maxOf(2, par / 4)

    /** Most moves that still earn two stars: par plus 75% (at least five moves). */
    fun twoStarLimit(par: Int): Int = par + maxOf(5, par * 3 / 4)

    fun stars(moves: Int, par: Int): Int = when {
        moves <= threeStarLimit(par) -> 3
        moves <= twoStarLimit(par) -> 2
        else -> 1
    }

    /** Finishing always pays; efficiency adds up to 1000 points on top. */
    fun score(moves: Int, par: Int): Score {
        val stars = stars(moves, par)
        val efficiency = (par.toDouble() / maxOf(moves, 1)).coerceAtMost(1.0)
        return Score(
            stars = stars,
            points = 500 + par * 20 + (efficiency * 1000).toInt(),
            coins = 10 + stars * 5,
        )
    }
}
