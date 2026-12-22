package com.sortpuzzle.studio.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** All callbacks of the SDK arrive on the main thread, which is also where this class is used. */
class AdMobAdsManager(
    private val context: Context,
    private val config: AdsConfig,
    private val scope: CoroutineScope,
) : AdsManager {

    override val rewardedReady = MutableStateFlow(false)
    override val privacyOptionsRequired = MutableStateFlow(false)

    private val consent: ConsentInformation by lazy { UserMessagingPlatform.getConsentInformation(context) }
    private var consentRequested = false
    private var initialized = false

    private val rewarded = Slot<RewardedAd>("rewarded", config.rewardedUnitId) { unit, loaded, failed ->
        RewardedAd.load(context, unit, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) = loaded(ad)
            override fun onAdFailedToLoad(error: LoadAdError) = failed(error)
        })
    }

    private val interstitial = Slot<InterstitialAd>("interstitial", config.interstitialUnitId) { unit, loaded, failed ->
        InterstitialAd.load(context, unit, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) = loaded(ad)
            override fun onAdFailedToLoad(error: LoadAdError) = failed(error)
        })
    }

    override fun start(activity: Activity) {
        if (!consentRequested) {
            consentRequested = true
            consent.requestConsentInfoUpdate(
                activity,
                ConsentRequestParameters.Builder().build(),
                {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                            error?.let { Log.w(TAG, "Consent form: ${it.message}") }
                            onConsentKnown()
                        }
                    }
                },
                { error ->
                    // Typically offline. A choice from an earlier session still applies.
                    Log.w(TAG, "Consent update: ${error.message}")
                    consentRequested = false
                    onConsentKnown()
                },
            )
        }
        // Consent given in an earlier session lets loading begin without waiting for the network.
        onConsentKnown()
    }

    private fun onConsentKnown() {
        privacyOptionsRequired.value =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds()) return
        if (!initialized) {
            initialized = true
            scope.launch(Dispatchers.IO) { MobileAds.initialize(context) }
        }
        rewarded.load()
        interstitial.load()
    }

    override fun showRewarded(activity: Activity, onResult: (Boolean) -> Unit) {
        val ad = rewarded.take() ?: return onResult(false)
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onResult(earned)
                rewarded.load()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${error.message}")
                onResult(false)
                rewarded.load()
            }
        }
        ad.show(activity) { earned = true }
    }

    override fun showInterstitial(activity: Activity, onShown: () -> Unit) {
        val ad = interstitial.take() ?: return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() = onShown()
            override fun onAdDismissedFullScreenContent() = interstitial.load()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = interstitial.load()
        }
        ad.show(activity)
    }

    override fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            error?.let { Log.w(TAG, "Privacy options: ${it.message}") }
            onConsentKnown()
        }
    }

    /** One preloaded ad. Failed loads retry with growing pauses, then wait for the next [load]. */
    private inner class Slot<T : Any>(
        private val name: String,
        private val unitId: String,
        private val request: (unitId: String, loaded: (T) -> Unit, failed: (LoadAdError) -> Unit) -> Unit,
    ) {
        private var ad: T? = null
        private var loadedAt = 0L
        private var loading = false
        private var retry: Job? = null

        private val expired get() = System.currentTimeMillis() - loadedAt > AD_LIFETIME_MS

        fun load(attempt: Int = 0) {
            if (unitId.isBlank() || loading || (ad != null && !expired)) return
            retry?.cancel()
            loading = true
            request(
                unitId,
                { loaded ->
                    loading = false
                    ad = loaded
                    loadedAt = System.currentTimeMillis()
                    publish()
                },
                { error ->
                    loading = false
                    Log.i(TAG, "No $name ad: ${error.message}")
                    if (attempt < MAX_RETRIES) {
                        retry = scope.launch(Dispatchers.Main) {
                            delay(RETRY_BASE_MS shl attempt)
                            load(attempt + 1)
                        }
                    }
                },
            )
        }

        fun take(): T? {
            val current = ad.takeUnless { expired }
            ad = null
            publish()
            if (current == null) load()
            return current
        }

        private fun publish() {
            rewardedReady.value = rewarded.ad != null
        }
    }

    private companion object {
        const val TAG = "Ads"
        const val MAX_RETRIES = 4
        const val RETRY_BASE_MS = 15_000L
        /** AdMob ads expire after an hour. */
        const val AD_LIFETIME_MS = 55 * 60_000L
    }
}
