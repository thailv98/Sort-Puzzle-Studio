package com.sortpuzzle.studio

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import com.sortpuzzle.studio.audio.SoundManager
import com.sortpuzzle.studio.data.LevelRepository
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.data.ProgressManager
import com.sortpuzzle.studio.game.GameDefinition
import com.sortpuzzle.studio.game.fruity.FruityGame
import com.sortpuzzle.studio.monetization.AdMobAdsManager
import com.sortpuzzle.studio.monetization.AdsConfig
import com.sortpuzzle.studio.monetization.AdsManager
import com.sortpuzzle.studio.monetization.DisabledAdsManager
import com.sortpuzzle.studio.monetization.InterstitialController
import com.sortpuzzle.studio.monetization.PlayStoreManager
import com.sortpuzzle.studio.monetization.StoreConfig
import com.sortpuzzle.studio.monetization.StoreManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class SortApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** Hand-written dependency graph. Tests pass their own store, ads and shop. */
class AppContainer(
    context: Context,
    /** The one line that decides which game this app is. */
    val game: GameDefinition = FruityGame,
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    store: DataStore<PlayerProgress> = ProgressManager.createStore(context, CoroutineScope(SupervisorJob() + Dispatchers.IO)),
    ads: AdsManager? = null,
    shop: StoreManager? = null,
) {
    val progress = ProgressManager(store, scope)
    val levels = LevelRepository(scope) { context.assets.open(game.levelsAsset).bufferedReader().use { it.readText() } }
    val sound: SoundManager by lazy { SoundManager(context) }

    val ads: AdsManager = ads ?: AdsConfig(BuildConfig.ADMOB_REWARDED_ID, BuildConfig.ADMOB_INTERSTITIAL_ID).let {
        if (it.enabled) AdMobAdsManager(context, it, scope) else DisabledAdsManager
    }
    val interstitials = InterstitialController(this.ads, progress, scope)

    val storeConfig = StoreConfig(BuildConfig.PRODUCT_REMOVE_ADS, BuildConfig.PRODUCT_PREMIUM, BuildConfig.PLAY_LICENSE_KEY)
    val shop: StoreManager = shop ?: PlayStoreManager(context, storeConfig, scope, progress::setEntitlements)
}
