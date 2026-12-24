package com.example.comnhalacanh

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.comnhalacanh.ui.home.HomeGreetingHeader
import com.example.comnhalacanh.ui.theme.ComNhaLaCanhTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class HomeGreetingScreenTest {
    @get:Rule val compose = createComposeRule()

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private val morning: LocalDateTime = LocalDateTime.of(2026, 12, 24, 9, 0)
    private val afternoon: LocalDateTime = LocalDateTime.of(2026, 12, 24, 15, 0)
    private val evening: LocalDateTime = LocalDateTime.of(2026, 12, 24, 19, 30)

    @Test fun namedUserGetsMorningGreeting() {
        compose.setContent {
            ComNhaLaCanhTheme { HomeGreetingHeader(displayName = "An", onProfile = {}, now = { morning }) }
        }
        compose.onNodeWithTag("home_greeting").assertTextEquals("Chào buổi sáng, An!")
        compose.onNodeWithTag("home_question").assertIsDisplayed()
    }

    @Test fun guestGetsEveningGreetingWithoutName() {
        compose.setContent {
            ComNhaLaCanhTheme { HomeGreetingHeader(displayName = null, onProfile = {}, now = { evening }) }
        }
        compose.onNodeWithTag("home_greeting").assertTextEquals("Chào buổi tối!")
    }

    @Test fun blankNameFallsBackToGreetingWithoutName() {
        compose.setContent {
            ComNhaLaCanhTheme { HomeGreetingHeader(displayName = "   ", onProfile = {}, now = { evening }) }
        }
        compose.onNodeWithTag("home_greeting").assertTextEquals("Chào buổi tối!")
    }

    @Test fun profileButtonCallsOnProfile() {
        var clicks = 0
        compose.setContent {
            ComNhaLaCanhTheme { HomeGreetingHeader(displayName = "An", onProfile = { clicks++ }, now = { morning }) }
        }
        compose.onNodeWithContentDescription("Cá nhân").performClick()
        assertEquals(1, clicks)
    }

    @Test fun returningToForegroundRefreshesGreeting() {
        var time = morning
        val owner = TestLifecycleOwner()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                ComNhaLaCanhTheme {
                    HomeGreetingHeader(displayName = "An", onProfile = {}, now = { time })
                }
            }
        }
        compose.onNodeWithTag("home_greeting").assertTextEquals("Chào buổi sáng, An!")

        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        time = afternoon
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()

        compose.onNodeWithTag("home_greeting").assertTextEquals("Chào buổi chiều, An!")
    }
}
