package com.sortpuzzle.studio.data

import com.sortpuzzle.engine.GameSession
import com.sortpuzzle.engine.Mechanic
import kotlinx.serialization.Serializable

enum class Booster { HINT, SHUFFLE, EXTRA_CONTAINER }

@Serializable
data class LevelResult(val stars: Int, val bestMoves: Int, val bestPoints: Int)

@Serializable
data class Settings(
    val sound: Boolean = true,
    val music: Boolean = true,
    val vibration: Boolean = true,
)

/** Lifetime counters that drive achievements. */
@Serializable
data class Stats(
    val moves: Int = 0,
    val containersCompleted: Int = 0,
    val wins: Int = 0,
    val boostersUsed: Int = 0,
    val dailyClaims: Int = 0,
)

@Serializable
data class DailyState(val lastClaimDay: Long? = null, val streak: Int = 0)

/** Things the player bought. Google Play is the source of truth; this copy keeps them usable offline. */
@Serializable
data class Entitlements(val adsRemoved: Boolean = false, val premium: Boolean = false) {
    val adFree: Boolean get() = adsRemoved || premium
}

/** Everything that is saved. New fields need defaults so that older saves keep loading. */
@Serializable
data class PlayerProgress(
    val results: Map<Int, LevelResult> = emptyMap(),
    val coins: Int = 100,
    val boosters: Map<Booster, Int> = mapOf(Booster.HINT to 3, Booster.SHUFFLE to 2, Booster.EXTRA_CONTAINER to 2),
    val stats: Stats = Stats(),
    val claimedAchievements: Set<String> = emptySet(),
    val daily: DailyState = DailyState(),
    val settings: Settings = Settings(),
    val entitlements: Entitlements = Entitlements(),
    val seenMechanics: Set<Mechanic> = emptySet(),
    /** Null follows the world's own style. */
    val containerStyle: String? = null,
    val session: GameSession? = null,
    val winsSinceInterstitial: Int = 0,
) {
    val completedLevels: Set<Int> get() = results.keys
    val totalStars: Int get() = results.values.sumOf { it.stars }
    fun boosterCount(booster: Booster): Int = boosters[booster] ?: 0
}
