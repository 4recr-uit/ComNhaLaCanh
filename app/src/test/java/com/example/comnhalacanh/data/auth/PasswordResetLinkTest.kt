package com.example.comnhalacanh.data.auth

import org.junit.Assert.*
import org.junit.Test

class PasswordResetLinkTest {
    @Test fun acceptsOnlyExpectedOriginAndToken() {
        val token = "A".repeat(43)
        assertEquals(token, PasswordResetLink.token("https://hdatuan.dev/reset-password?token=$token"))
        for (value in listOf("http://hdatuan.dev/reset-password?token=$token", "https://evil.example/reset-password?token=$token", "https://hdatuan.dev/reset-password?token=$token&other=1", "https://hdatuan.dev/reset-password?token=bad", "https://hdatuan.dev/reset-password?token=$token#fragment")) {
            assertNull(PasswordResetLink.token(value))
        }
    }
}
