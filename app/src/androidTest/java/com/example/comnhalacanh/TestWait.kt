package com.example.comnhalacanh

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.ComposeTimeoutException

/** Wait for the requested result, including asynchronous debounce/network state. */
fun ComposeContentTestRule.awaitAssertion(assertion: () -> Unit) {
    try {
        waitUntil(timeoutMillis = 5_000) {
            try { assertion(); true } catch (_: AssertionError) { false }
        }
    } catch (timeout: ComposeTimeoutException) {
        assertion() // Preserve the actual failed assertion and semantics in the report.
        throw timeout
    }
    assertion()
}
