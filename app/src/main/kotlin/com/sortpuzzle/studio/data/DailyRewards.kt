package com.sortpuzzle.studio.data

/** A seven-day reward cycle. Missing a day starts it over. Days are local epoch days. */
object DailyRewards {
    val cycle: List<Reward> = listOf(
        Reward(coins = 30),
        Reward(boosters = mapOf(Booster.HINT to 1)),
        Reward(coins = 50),
        Reward(boosters = mapOf(Booster.SHUFFLE to 1)),
        Reward(coins = 80),
        Reward(boosters = mapOf(Booster.EXTRA_CONTAINER to 1)),
        Reward(coins = 150, boosters = Booster.entries.associateWith { 1 }),
    )

    data class Status(
        /** Position in [cycle] that is claimable now, or claimable next when [canClaim] is false. */
        val dayIndex: Int,
        val canClaim: Boolean,
        /** Days of the current cycle already collected. */
        val collected: Int,
    )

    fun status(state: DailyState, today: Long): Status {
        val last = state.lastClaimDay
        val streakAlive = last != null && today <= last + 1
        val streak = if (streakAlive) state.streak else 0
        // Moving the clock back must not make a claimed day available again.
        val canClaim = last == null || today > last
        val index = streak % cycle.size
        return Status(
            dayIndex = index,
            canClaim = canClaim,
            collected = if (!canClaim && index == 0 && streak > 0) cycle.size else index,
        )
    }

    fun rewardFor(dayIndex: Int, premium: Boolean): Reward {
        val base = cycle[dayIndex]
        return if (premium) Reward(base.coins * 2, base.boosters.mapValues { it.value * 2 }) else base
    }

    /** Returns null when today's reward was already collected. */
    fun claim(progress: PlayerProgress, today: Long): PlayerProgress? {
        val status = status(progress.daily, today)
        if (!status.canClaim) return null
        val streakAlive = progress.daily.lastClaimDay == today - 1
        return Economy.grant(progress, rewardFor(status.dayIndex, progress.entitlements.premium)).copy(
            daily = DailyState(lastClaimDay = today, streak = if (streakAlive) progress.daily.streak + 1 else 1),
            stats = progress.stats.copy(dailyClaims = progress.stats.dailyClaims + 1),
        )
    }
}
