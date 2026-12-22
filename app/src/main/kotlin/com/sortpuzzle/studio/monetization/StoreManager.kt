package com.sortpuzzle.studio.monetization

import android.app.Activity
import com.sortpuzzle.studio.data.Entitlements
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class StoreProduct(val id: String, val price: String)

sealed interface StoreState {
    data object Connecting : StoreState
    /** Google Play is missing, offline, or knows none of the configured products. */
    data object Unavailable : StoreState
    data class Ready(val products: List<StoreProduct>) : StoreState
}

enum class StoreMessage { PURCHASED, PENDING, FAILED, RESTORED, NOTHING_TO_RESTORE }

interface StoreManager {
    val state: StateFlow<StoreState>
    val messages: Flow<StoreMessage>

    /** Connects, loads prices and syncs purchases. Safe to call whenever the app is resumed. */
    fun refresh()
    fun buy(activity: Activity, productId: String)
    fun restore()
}

data class StoreConfig(val removeAdsId: String, val premiumId: String, val licenseKey: String) {
    val productIds: List<String> get() = listOf(removeAdsId, premiumId)

    fun entitlementsFor(owned: Collection<String>) =
        Entitlements(adsRemoved = removeAdsId in owned, premium = premiumId in owned)
}
