package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayoraUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `first launch renders Playora home, allows adding game, logging time, and navigating tabs`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PLAYORA").assertIsDisplayed()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Welcome to Playora").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Add Game sheet from Home and create a manual game
        composeTestRule.onNodeWithTag("home_add_game_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("game_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("game_name_input").performTextInput("Stardew Valley")
        composeTestRule.onNodeWithTag("save_game_button").performScrollTo().performClick()

        // Navigate to Games tab and confirm the saved game is displayed
        composeTestRule.onNodeWithTag("nav_games").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Stardew Valley").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Stardew Valley").assertIsDisplayed()

        // Return Home and log a 2h 30m manual session
        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_log_time_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("duration_hours_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("duration_hours_input").performTextReplacement("2")
        composeTestRule.onNodeWithTag("duration_minutes_input").performTextReplacement("30")
        composeTestRule.onNodeWithTag("save_manual_time_button").performScrollTo().performClick()

        // Wait until lifetime total on Home reflects 2h 30m
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("2h 30m").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_screen_list")
            .performScrollToNode(hasTestTag("home_lifetime_total"))
        composeTestRule.onNodeWithTag("home_lifetime_total").assertTextEquals("2h 30m")

        // Navigate to Stats, History, and Settings
        composeTestRule.onNodeWithTag("nav_stats").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Analytics & Charts").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("History & Calendar").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Settings & Privacy").assertIsDisplayed()
    }

    @Test
    fun `playora 2_0 companion tools open journal, goals, compare lab, wrapped, and opaque glass setting`() {
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_open_journal_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Journal: open, add an entry, verify, return Home
        composeTestRule.onNodeWithTag("home_open_journal_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("journal_add_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("journal_add_fab").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("journal_title_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("journal_title_input").performTextInput("First Glass Memory")
        composeTestRule.onNodeWithTag("journal_body_input").performTextInput("Tested Playora 2.0 journal editor.")
        composeTestRule.onNodeWithTag("journal_save_button").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("First Glass Memory").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("journal_back_button").performClick()

        // Goals
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_open_goals_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_open_goals_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("goals_screen_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("goals_back_button").performClick()

        // Comparison Lab
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_open_compare_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_open_compare_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("comparison_lab_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("compare_back_button").performClick()

        // Wrapped
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_open_wrapped_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_open_wrapped_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("wrapped_screen_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("wrapped_back_button").performClick()

        // Settings opaque glass toggle
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("settings_screen_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("opaque_glass_toggle"))
        composeTestRule.onNodeWithTag("opaque_glass_toggle").performClick()
    }
}
