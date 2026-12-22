package com.sortpuzzle.studio

import android.app.Activity
import androidx.datastore.core.DataStore
import com.sortpuzzle.engine.LevelPack
import com.sortpuzzle.engine.MatchingTopRule
import com.sortpuzzle.engine.MoveValidator
import com.sortpuzzle.engine.Solver
import com.sortpuzzle.engine.SolveResult
import com.sortpuzzle.engine.GameState
import com.sortpuzzle.engine.Move
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.monetization.AdsManager
import com.sortpuzzle.studio.monetization.StoreManager
import com.sortpuzzle.studio.monetization.StoreMessage
import com.sortpuzzle.studio.monetization.StoreState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class MemoryStore(initial: PlayerProgress = PlayerProgress()) : DataStore<PlayerProgress> {
    override val data = MutableStateFlow(initial)
    private val lock = Mutex()
    override suspend fun updateData(transform: suspend (t: PlayerProgress) -> PlayerProgress): PlayerProgress =
        lock.withLock { transform(data.value).also { data.value = it } }
}

class FakeAds(ready: Boolean = false, private val earn: Boolean = true) : AdsManager {
    override val rewardedReady = MutableStateFlow(ready)
    override val privacyOptionsRequired = MutableStateFlow(false)
    var starts = 0
    var interstitials = 0
    override fun start(activity: Activity) { starts++ }
    override fun showRewarded(activity: Activity, onResult: (Boolean) -> Unit) = onResult(earn)
    override fun showInterstitial(activity: Activity, onShown: () -> Unit) { interstitials++; onShown() }
    override fun showPrivacyOptions(activity: Activity) = Unit
}

class FakeShop(initial: StoreState = StoreState.Unavailable) : StoreManager {
    override val state = MutableStateFlow(initial)
    val outbox = Channel<StoreMessage>(Channel.UNLIMITED)
    override val messages = outbox.receiveAsFlow()
    val bought = mutableListOf<String>()
    var restores = 0
    override fun refresh() = Unit
    override fun buy(activity: Activity, productId: String) { bought += productId }
    override fun restore() { restores++ }
}

val levelJson: String by lazy { File("src/main/assets/levels/levels.json").readText() }
val shippedLevels by lazy { LevelPack.parse(levelJson).levels }

fun solution(state: GameState): List<Move> =
    (Solver(MoveValidator(MatchingTopRule()), weight = 3).solve(state) as SolveResult.Solved).moves
