package com.example.comnhalacanh.ui.fridge

import org.junit.Assert.assertEquals
import org.junit.Test

class FridgeModelsTest {
    @Test fun formatsVietnameseDecimalAndWholeQuantities() {
        assertEquals("1,5", formatQuantity(1.5))
        assertEquals("2", formatQuantity(2.0))
    }
}
