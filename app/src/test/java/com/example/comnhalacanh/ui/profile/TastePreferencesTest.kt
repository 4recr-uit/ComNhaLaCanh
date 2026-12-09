package com.example.comnhalacanh.ui.profile

import org.junit.Assert.*
import org.junit.Test

class TastePreferencesTest {
    @Test fun spiceIsExclusiveWithoutClearingOtherGroups() {
        val state = TastePreferences().choose("mild").choose("vegetables").choose("shrimp").choose("hot")
        assertFalse("mild" in state.selected)
        assertTrue(state.selected.containsAll(listOf("hot", "vegetables", "shrimp")))
        assertEquals(state, state.choose("hot"))
    }

    @Test fun multipleSelectionsToggleAndReturnToOriginalDirtyState() {
        val saved = TastePreferences().choose("vegetables").choose("less_sweet")
        assertEquals(saved, saved.choose("vegetables").choose("vegetables"))
        assertEquals(saved, saved.choose("not_an_option"))
        assertTrue(saved.choose("vegetables").choose("less_sweet").isEmpty)
    }

    @Test fun summariesDistinguishAvoidedIngredientsFromFavorites() {
        val state = TastePreferences().choose("shrimp").choose("soup")
        assertEquals(listOf(com.example.comnhalacanh.R.string.taste_soup, com.example.comnhalacanh.R.string.taste_avoid_shrimp), state.summaryLabels)
    }
}
