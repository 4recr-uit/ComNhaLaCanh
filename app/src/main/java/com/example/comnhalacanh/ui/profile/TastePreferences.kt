package com.example.comnhalacanh.ui.profile

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.listSaver
import com.example.comnhalacanh.R

enum class TasteGroup { Spice, Favorites, Avoided }

data class TasteOption(
    val id: String,
    val group: TasteGroup,
    @param:StringRes val label: Int,
    @param:StringRes val summary: Int = label,
)

val TasteChoices = listOf(
    TasteOption("no_chilli", TasteGroup.Spice, R.string.taste_no_chilli),
    TasteOption("mild", TasteGroup.Spice, R.string.taste_mild),
    TasteOption("medium", TasteGroup.Spice, R.string.taste_medium),
    TasteOption("hot", TasteGroup.Spice, R.string.taste_hot),
    TasteOption("less_sweet", TasteGroup.Favorites, R.string.taste_less_sweet),
    TasteOption("rich", TasteGroup.Favorites, R.string.taste_rich),
    TasteOption("vegetables", TasteGroup.Favorites, R.string.taste_vegetables),
    TasteOption("soup", TasteGroup.Favorites, R.string.taste_soup),
    TasteOption("braised", TasteGroup.Favorites, R.string.taste_braised),
    TasteOption("shrimp", TasteGroup.Avoided, R.string.taste_shrimp, R.string.taste_avoid_shrimp),
    TasteOption("peanut", TasteGroup.Avoided, R.string.taste_peanut, R.string.taste_avoid_peanut),
    TasteOption("mushroom", TasteGroup.Avoided, R.string.taste_mushroom, R.string.taste_avoid_mushroom),
)

/** UI preferences only: these do not filter recipes or represent allergy screening. */
@Immutable
data class TastePreferences(val selected: List<String> = emptyList()) {
    val isEmpty: Boolean get() = selected.isEmpty()
    val summaryLabels: List<Int> get() = TasteChoices.filter { it.id in selected }.map { it.summary }

    fun choose(id: String): TastePreferences {
        val option = TasteChoices.find { it.id == id } ?: return this
        val next = if (option.group == TasteGroup.Spice) {
            selected.filterNot { existing -> TasteChoices.any { it.id == existing && it.group == TasteGroup.Spice } } + id
        } else if (id in selected) selected - id else selected + id
        // Canonical order makes dirty-state comparison independent of the order of taps.
        return TastePreferences(TasteChoices.map { it.id }.filter { it in next })
    }

    companion object {
        val Saver = listSaver<TastePreferences, String>(
            save = { it.selected },
            restore = { ids -> TastePreferences(TasteChoices.map { it.id }.filter { it in ids }) },
        )
    }
}
