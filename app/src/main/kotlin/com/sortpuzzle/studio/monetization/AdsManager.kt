package com.sortpuzzle.studio.monetization

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the game needs from an ad network. The UI only offers an ad while one is ready. */
interface AdsManager {
    val rewardedReady: StateFlow<Boolean>
    val privacyOptionsRequired: StateFlow<Boolean>

    /** Asks for consent where the law requires it, then starts loading. Safe to call repeatedly. */
    fun start(activity: Activity)

    /** Calls [onResult] exactly once, with true only when the reward was earned. */
    fun showRewarded(activity: Activity, onResult: (Boolean) -> Unit)

    /** Shows an interstitial if one is loaded. [onShown] runs only when it really appeared. */
    fun showInterstitial(activity: Activity, onShown: () -> Unit)

    fun showPrivacyOptions(activity: Activity)
}

/** Used when no ad units are configured: the game simply has no ads. */
object DisabledAdsManager : AdsManager {
    override val rewardedReady: StateFlow<Boolean> = MutableStateFlow(false)
    override val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)
    override fun start(activity: Activity) = Unit
    override fun showRewarded(activity: Activity, onResult: (Boolean) -> Unit) = onResult(false)
    override fun showInterstitial(activity: Activity, onShown: () -> Unit) = Unit
    override fun showPrivacyOptions(activity: Activity) = Unit
}

data class AdsConfig(val rewardedUnitId: String, val interstitialUnitId: String) {
    val enabled: Boolean get() = rewardedUnitId.isNotBlank() || interstitialUnitId.isNotBlank()
}

/** Keeps interstitials rare: never early in the campaign, never back to back, never for payers. */
object InterstitialPolicy {
    const val FIRST_ELIGIBLE_LEVEL = 6
    const val WINS_BETWEEN_ADS = 3
    const val MIN_INTERVAL_MS = 150_000L

    fun shouldShow(levelId: Int, winsSinceLast: Int, millisSinceLast: Long?, adFree: Boolean): Boolean =
        !adFree &&
            levelId >= FIRST_ELIGIBLE_LEVEL &&
            winsSinceLast >= WINS_BETWEEN_ADS &&
            (millisSinceLast == null || millisSinceLast >= MIN_INTERVAL_MS)
}
