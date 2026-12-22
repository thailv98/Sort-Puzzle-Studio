package com.sortpuzzle.studio.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sortpuzzle.engine.Mechanic
import com.sortpuzzle.studio.AppContainer
import com.sortpuzzle.studio.FakeAds
import com.sortpuzzle.studio.FakeShop
import com.sortpuzzle.studio.MemoryStore
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.Entitlements
import com.sortpuzzle.studio.data.LevelResult
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.monetization.StoreMessage
import com.sortpuzzle.studio.monetization.StoreProduct
import com.sortpuzzle.studio.monetization.StoreState
import com.sortpuzzle.studio.shippedLevels
import com.sortpuzzle.studio.solution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Drives the real app through its real navigation. Only storage, ads and billing are replaced. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val ads = FakeAds()
    private val shop = FakeShop()
    private lateinit var store: MemoryStore

    private fun veteran(levels: Int, coins: Int = 500) = PlayerProgress(
        results = (1..levels).associateWith { LevelResult(if (it % 4 == 0) 2 else 3, 12, 1500) }, coins = coins,
    )

    private fun launch(progress: PlayerProgress = PlayerProgress()) {
        store = MemoryStore(progress)
        val container = AppContainer(ApplicationProvider.getApplicationContext(), store = store, ads = ads, shop = shop)
        rule.setContent { SortGameApp(container) }
    }

    private val saved get() = store.data.value
    private fun node(tag: String) = rule.onNodeWithTag(tag)
    private fun await(tag: String) = rule.waitUntil(15_000) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    /** Reading a plain value does not run the main looper, so it has to be pumped explicitly. */
    private fun awaitSave(condition: () -> Boolean) = rule.waitUntil(15_000) { rule.waitForIdle(); condition() }
    private fun awaitText(text: String) = rule.waitUntil(15_000) { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    private fun SemanticsNodeInteraction.tap() = performClick().also { rule.waitForIdle() }

    /** Buttons are disabled while an earlier booster is still being worked out. */
    private fun booster(name: String) {
        rule.waitUntil(15_000) { rule.onAllNodes(hasTestTag("booster_$name") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        node("booster_$name").tap()
    }

    /** Writes a picture for human review; see app/build/screenshots. */
    private fun shot(name: String) {
        rule.waitForIdle()
        val file = File(System.getProperty("screenshots.dir"), "$name.png").apply { parentFile!!.mkdirs() }
        val view = (rule.onAllNodes(isRoot()).onLast().fetchSemanticsNode().root as ViewRootForTest).view.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun play(level: Int) {
        solution(shippedLevels[level - 1].initialState()).forEach {
            node("container_${it.from}").tap()
            node("container_${it.to}").tap()
        }
    }

    @Test fun `a new player goes straight into the tutorial and on to level two`() {
        launch()
        node("splash").assertIsDisplayed()
        await("container_0")
        awaitText("Tap this basket to pick up the fruit")
        shot("tutorial")
        play(1)
        await("result")
        rule.mainClock.advanceTimeBy(1_500)
        shot("result")
        assertEquals(3, saved.results.getValue(1).stars)
        assertTrue("ads start only after the first win", ads.starts > 0)
        assertEquals(0, ads.interstitials)
        node("next").performScrollTo().tap()
        awaitText("Level 2")
        rule.onNodeWithContentDescription("Back").tap()
        await("play")
        shot("home")
    }

    @Test fun `ads do not start before the first win`() {
        launch()
        await("container_0")
        assertEquals(0, ads.starts)
    }

    @Test fun `fruit can be dragged between baskets`() {
        launch(veteran(5))
        await("play"); node("play").tap(); await("container_0")
        val move = solution(shippedLevels[5].initialState()).first()
        fun centre(i: Int): Offset = node("container_$i").fetchSemanticsNode().boundsInRoot.center
        val board = node("board").fetchSemanticsNode().boundsInRoot.topLeft
        val from = centre(move.from) - board
        val to = centre(move.to) - board
        node("board").performTouchInput { down(from); moveTo(from + Offset(40f, -40f)); moveTo((from + to) / 2f) }
        shot("dragging")
        node("board").performTouchInput { moveTo(to); up() }
        rule.waitForIdle()
        node("moves").assertIsDisplayed()
        rule.onNodeWithText("Moves 1").assertIsDisplayed()
        node("undo").assertIsEnabled().tap()
        rule.onNodeWithText("Moves 0").assertIsDisplayed()
        // Letting go outside any basket puts the fruit back.
        node("board").performTouchInput { down(from); moveTo(from + Offset(40f, -40f)); moveTo(Offset(2f, 2f)); up() }
        rule.onNodeWithText("Moves 0").assertIsDisplayed()
    }

    @Test fun `boosters, shop dialog and restart work in a level`() {
        launch(veteran(12).copy(boosters = mapOf(Booster.HINT to 1, Booster.EXTRA_CONTAINER to 1), coins = 60))
        ads.rewardedReady.value = true
        await("play"); node("play").tap(); await("container_0")
        rule.onNodeWithContentDescription("Restart").assertIsNotEnabled()
        booster("HINT")
        awaitSave { saved.boosterCount(Booster.HINT) == 0 }
        shot("hint")
        booster("EXTRA_CONTAINER")
        await("container_${shippedLevels[12].containers.size}")
        booster("SHUFFLE")
        await("watch_ad")
        shot("get_booster")
        node("watch_ad").tap()
        awaitSave { saved.boosterCount(Booster.SHUFFLE) == 1 }
        booster("SHUFFLE")
        awaitSave { saved.boosterCount(Booster.SHUFFLE) == 0 }
        val move = solution(saved.session!!.state).first()
        node("container_${move.from}").tap(); node("container_${move.to}").tap()
        node("restart").tap()
        node("confirm_restart").tap()
        rule.onNodeWithText("Moves 0").assertIsDisplayed()
    }

    @Test fun `mechanics are introduced and drawn`() {
        launch(veteran(33))
        await("play"); node("play").tap()
        await("got_it")
        shot("introduction")
        node("got_it").tap()
        shot("level_34")
        awaitSave { Mechanic.LOCKED_CONTAINER in saved.seenMechanics }
    }

    @Test fun `levels unlock in order and locked ones cannot be opened`() {
        launch(veteran(34))
        await("worlds"); node("worlds").tap()
        shot("worlds")
        node("world_3").performScrollTo().assertIsNotEnabled()
        node("world_2").performScrollTo().tap()
        await("level_grid")
        shot("levels")
        node("level_36").assertIsNotEnabled()
        node("level_34").assertIsEnabled()
        node("level_35").tap()
        await("container_0")
        rule.onNodeWithText("Level 35").assertIsDisplayed()
    }

    @Test fun `daily gift and awards pay out once`() {
        launch(veteran(11, coins = 0))
        await("daily"); node("daily").tap()
        shot("daily")
        node("claim_daily").performScrollTo().tap()
        node("claim_daily").assertIsNotEnabled()
        assertEquals(30, saved.coins)
        rule.onNodeWithContentDescription("Back").tap()
        node("achievements").tap()
        shot("achievements")
        node("claim_levels_10").tap()
        awaitSave { "levels_10" in saved.claimedAchievements }
        assertEquals(70, saved.coins)
        node("achievement_list").performScrollToNode(hasText("Loyal gardener"))
    }

    @Test fun `settings are stored and reset asks first`() {
        launch(veteran(4))
        await("play")
        rule.onNodeWithContentDescription("Settings").tap()
        node("toggle_music").assertIsOn().tap()
        node("toggle_music").assertIsOff()
        assertEquals(false, saved.settings.music)
        shot("settings")
        node("reset").tap()
        node("reset_confirm").tap()
        assertTrue(saved.results.isEmpty())
        node("about").tap()
        rule.onNodeWithText("Credits").assertIsDisplayed()
        shot("about")
    }

    @Test fun `shop sells boosters, styles and products`() {
        shop.state.value = StoreState.Ready(listOf(StoreProduct("remove_ads", "$2.99"), StoreProduct("premium", "$5.99")))
        launch(veteran(30, coins = 60))
        await("shop"); node("shop").tap()
        shot("shop")
        node("shop_HINT").performScrollTo().tap()
        assertEquals(4, saved.boosterCount(Booster.HINT))
        assertEquals(30, saved.coins)
        node("shop_EXTRA_CONTAINER").assertIsNotEnabled()
        node("style_glass").performScrollTo().tap()
        assertEquals("glass", saved.containerStyle)
        node("style_bamboo").performScrollTo().assertIsNotEnabled()
        node("buy_premium").performScrollTo().tap()
        assertEquals(listOf("premium"), shop.bought)
        node("restore").performScrollTo().tap()
        assertEquals(1, shop.restores)
        shop.outbox.trySend(StoreMessage.NOTHING_TO_RESTORE)
        awaitText("No earlier purchases were found.")
    }

    @Test fun `without Google Play the shop explains itself`() {
        launch(veteran(3))
        await("shop"); node("shop").tap()
        node("store_retry").performScrollTo().assertIsDisplayed()
        shot("shop_offline")
    }

    @Test fun `interstitials respect the policy`() {
        launch(veteran(19).copy(winsSinceInterstitial = 2))
        await("play"); node("play").tap(); await("container_0")
        play(20)
        await("home"); node("home").performScrollTo().tap()
        assertEquals(1, ads.interstitials)
        awaitSave { saved.winsSinceInterstitial == 0 }
    }

    @Test fun `players without ads see no interstitials`() {
        launch(veteran(19).copy(winsSinceInterstitial = 9, entitlements = Entitlements(adsRemoved = true)))
        await("play"); node("play").tap(); await("container_0")
        play(20)
        await("home"); node("home").performScrollTo().tap()
        assertEquals(0, ads.interstitials)
    }

    @Test fun `finishing the last level ends the campaign`() {
        launch(veteran(99).copy(seenMechanics = Mechanic.entries.toSet()))
        await("play"); node("play").tap(); await("container_0")
        shot("level_100")
        play(100)
        await("result")
        rule.onNodeWithText("Next level").assertDoesNotExist()
        assertEquals(100, saved.results.size)
        assertNull(saved.session)
        node("home").performScrollTo().tap()
        await("play")
        node("worlds").tap()
        node("world_3").performScrollTo().assertIsEnabled()
    }

    @Test @Config(qualifiers = "w320dp-h533dp-hdpi")
    fun `small phones show everything`() {
        launch(veteran(95).copy(seenMechanics = Mechanic.entries.toSet()))
        await("play"); shot("small_home")
        node("play").performScrollTo().tap(); await("container_0")
        shot("small_game")
        play(96)
        await("next"); node("next").performScrollTo().assertIsDisplayed()
        shot("small_result")
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun `landscape puts the controls beside the board`() {
        launch(veteran(69).copy(seenMechanics = Mechanic.entries.toSet()))
        await("play"); shot("land_home")
        node("play").tap(); await("container_0")
        node("booster_HINT").assertIsDisplayed()
        shot("land_game")
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun `tablets show everything`() {
        launch(veteran(69).copy(seenMechanics = Mechanic.entries.toSet()))
        await("play"); shot("tablet_home")
        node("play").tap(); await("container_0")
        shot("tablet_game")
    }
}
