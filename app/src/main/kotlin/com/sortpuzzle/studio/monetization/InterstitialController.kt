package com.sortpuzzle.studio.monetization

import android.app.Activity
import android.os.SystemClock
import com.sortpuzzle.studio.data.ProgressManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Applies [InterstitialPolicy] to live data and keeps its counters. */
class InterstitialController(
    private val ads: AdsManager,
    private val progress: ProgressManager,
    private val scope: CoroutineScope,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private var lastShown: Long? = null

    /** Call when the player leaves the result of [levelId]. */
    fun onLevelFinished(activity: Activity, levelId: Int) {
        val current = progress.progress.value ?: return
        val sinceLast = lastShown?.let { clock() - it }
        if (!InterstitialPolicy.shouldShow(levelId, current.winsSinceInterstitial, sinceLast, current.entitlements.adFree)) return
        ads.showInterstitial(activity) {
            lastShown = clock()
            scope.launch { progress.resetInterstitialCounter() }
        }
    }
}
