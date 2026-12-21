package com.example.comnhalacanh

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test

class PasswordResetIntentTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun resetLinkOpensFormAndSurvivesActivityRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity {
                val link = Uri.parse("https://hdatuan.dev/reset-password?token=" + "A".repeat(43))
                it.startActivity(Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java))
            }
            compose.waitUntil(10_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Đặt mật khẩu mới"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Đặt mật khẩu mới").assertIsDisplayed()
            activity.recreate()
            compose.onNodeWithText("Đặt mật khẩu mới").assertIsDisplayed()
        }
    }

    @Test fun resetLinkDeliveredToRunningActivityOpensForm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity {
                val link = Uri.parse("https://hdatuan.dev/reset-password?token=" + "A".repeat(43))
                it.startActivity(Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java))
            }
            compose.waitUntil(10_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Đặt mật khẩu mới"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Đặt mật khẩu mới").assertIsDisplayed()
        }
    }
}
