package com.sortpuzzle.studio.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sortpuzzle.studio.MainActivity
import com.sortpuzzle.studio.shippedLevels
import com.sortpuzzle.studio.solution
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The shipped wiring: real activity, real DataStore, real ads and billing classes without a backend. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun `a level in progress survives recreation of the activity`() {
        rule.waitUntil(20_000) { rule.onAllNodes(hasTestTag("container_0")).fetchSemanticsNodes().isNotEmpty() }
        val move = solution(shippedLevels.first().initialState()).first()
        rule.onNodeWithTag("container_${move.from}").performClick()
        rule.onNodeWithTag("container_${move.to}").performClick()
        rule.onNodeWithText("Moves 1").assertIsDisplayed()

        rule.activityRule.scenario.recreate()

        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Moves 1")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Level 1").assertIsDisplayed()
        rule.onNodeWithTag("undo").performClick()
        rule.onNodeWithText("Moves 0").assertIsDisplayed()
    }

    @Test fun `a level in progress is offered again after the app was closed`() {
        rule.waitUntil(20_000) { rule.onAllNodes(hasTestTag("container_0")).fetchSemanticsNodes().isNotEmpty() }
        val move = solution(shippedLevels.first().initialState()).first()
        rule.onNodeWithTag("container_${move.from}").performClick()
        rule.onNodeWithTag("container_${move.to}").performClick()
        rule.onNodeWithText("Moves 1").assertIsDisplayed()
        rule.activityRule.scenario.close()

        ActivityScenario.launch(MainActivity::class.java).use {
            rule.waitUntil(20_000) { rule.onAllNodes(hasTestTag("play")).fetchSemanticsNodes().isNotEmpty() }
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNodeWithTag("play").performClick()
            rule.waitUntil(20_000) { rule.onAllNodes(hasText("Moves 1")).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
