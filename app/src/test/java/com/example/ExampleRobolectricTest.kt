package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appName_isFocusLock() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("FocusLock", appName)
    }

    @Test
    fun navigationJourney_welcomeToDashboardAndTabs() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_continue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_continue_button").performClick()
        composeRule.waitForIdle()

        // Home Dashboard should now be visible
        composeRule.onNodeWithTag("home_quick_focus_button").assertIsDisplayed()

        // Navigate to App Blocking
        composeRule.onNodeWithTag("nav_app_blocking").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocking_tab_reels").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YouTube Shorts").assertIsDisplayed()

        // Navigate to Focus Timer
        composeRule.onNodeWithTag("nav_focus_timer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timer_start_button").assertIsDisplayed()

        // Navigate to Screen Time Stats
        composeRule.onNodeWithTag("nav_screen_time").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Screen-Time Insights").assertIsDisplayed()

        // Navigate to Settings
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings & Customization").assertIsDisplayed()
    }
}
