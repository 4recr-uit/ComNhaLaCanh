package com.example.comnhalacanh.data.network

import org.junit.Assert.*
import org.junit.Test

class ApiOriginTest {
    @Test fun productionOriginAndBothDefaultClientsInitialize() {
        assertTrue(ApiOrigin.parse("https://api.hdatuan.dev/", false).isHttps)
        // Construction must succeed before MainActivity can display the guest screen.
        assertNotNull(com.example.comnhalacanh.data.remote.ApiClient().kitchenApi)
        assertNotNull(ApiClient.auth())
    }

    @Test fun localHttpIsOnlyAcceptedWhenExplicitlyEnabled() {
        assertEquals("127.0.0.1", ApiOrigin.parse("http://127.0.0.1:8080/", true).host)
        for (url in listOf("", "http://127.0.0.1:8080/", "http://example.com/", "https://user:password@example.com/", "https://example.com/path", "https://example.com/?key=value")) {
            assertThrows(IllegalArgumentException::class.java) { ApiOrigin.parse(url, false) }
        }
        assertThrows(IllegalArgumentException::class.java) { ApiOrigin.parse("http://example.com/", true) }
    }
}
