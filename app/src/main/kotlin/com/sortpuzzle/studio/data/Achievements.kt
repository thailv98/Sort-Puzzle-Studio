package com.sortpuzzle.studio.data

import androidx.annotation.StringRes
import com.sortpuzzle.studio.R

class Achievement(
    val id: String,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    val target: Int,
    val coins: Int,
    private val counter: (PlayerProgress) -> Int,
) {
    fun current(progress: PlayerProgress): Int = counter(progress).coerceAtMost(target)
    fun isUnlocked(progress: PlayerProgress): Boolean = counter(progress) >= target
    fun isClaimable(progress: PlayerProgress): Boolean = isUnlocked(progress) && id !in progress.claimedAchievements
}

object Achievements {
    val all: List<Achievement> = listOf(
        Achievement("first_win", R.string.ach_first_win, R.string.ach_first_win_desc, 1, 20) { it.results.size },
        Achievement("levels_10", R.string.ach_levels_10, R.string.ach_levels_10_desc, 10, 40) { it.results.size },
        Achievement("levels_33", R.string.ach_levels_33, R.string.ach_levels_33_desc, 33, 80) { it.results.size },
        Achievement("levels_66", R.string.ach_levels_66, R.string.ach_levels_66_desc, 66, 150) { it.results.size },
        Achievement("levels_100", R.string.ach_levels_100, R.string.ach_levels_100_desc, 100, 300) { it.results.size },
        Achievement("stars_30", R.string.ach_stars_30, R.string.ach_stars_30_desc, 30, 50) { it.totalStars },
        Achievement("stars_150", R.string.ach_stars_150, R.string.ach_stars_150_desc, 150, 150) { it.totalStars },
        Achievement("stars_300", R.string.ach_stars_300, R.string.ach_stars_300_desc, 300, 500) { it.totalStars },
        Achievement("perfect_10", R.string.ach_perfect_10, R.string.ach_perfect_10_desc, 10, 60) { p -> p.results.values.count { it.stars == 3 } },
        Achievement("baskets_50", R.string.ach_baskets_50, R.string.ach_baskets_50_desc, 50, 50) { it.stats.containersCompleted },
        Achievement("baskets_500", R.string.ach_baskets_500, R.string.ach_baskets_500_desc, 500, 200) { it.stats.containersCompleted },
        Achievement("moves_1000", R.string.ach_moves_1000, R.string.ach_moves_1000_desc, 1000, 100) { it.stats.moves },
        Achievement("boosters_10", R.string.ach_boosters_10, R.string.ach_boosters_10_desc, 10, 50) { it.stats.boostersUsed },
        Achievement("daily_7", R.string.ach_daily_7, R.string.ach_daily_7_desc, 7, 100) { it.stats.dailyClaims },
    )

    /** Returns null when it is not claimable. */
    fun claim(progress: PlayerProgress, id: String): PlayerProgress? {
        val achievement = all.firstOrNull { it.id == id && it.isClaimable(progress) } ?: return null
        return progress.copy(
            coins = progress.coins + achievement.coins,
            claimedAchievements = progress.claimedAchievements + id,
        )
    }

    fun claimableCount(progress: PlayerProgress): Int = all.count { it.isClaimable(progress) }
}
