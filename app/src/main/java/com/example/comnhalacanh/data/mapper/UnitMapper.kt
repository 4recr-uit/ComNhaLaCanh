package com.example.comnhalacanh.data.mapper

import java.text.Normalizer
import java.util.Locale

/**
 * Maps between backend canonical unit codes and Vietnamese UI display labels.
 * Aligned with backend internal/units/convert.go.
 */
object UnitMapper {
    private val displayLabels = mapOf(
        "g" to "g",
        "kg" to "kg",
        "ml" to "ml",
        "l" to "l",
        "qua" to "quả",
        "mieng" to "miếng",
        "cu" to "củ",
        "tep" to "tép",
        "nhanh" to "nhánh",
        "bia" to "bìa",
        "thia-canh" to "thìa canh",
        "thia-ca-phe" to "thìa cà phê",
    )

    private val aliases = mapOf(
        "g" to "g",
        "gram" to "g",
        "grams" to "g",
        "gr" to "g",
        "gam" to "g",
        "kg" to "kg",
        "kilogram" to "kg",
        "kilograms" to "kg",
        "kilo" to "kg",
        "ml" to "ml",
        "milliliter" to "ml",
        "l" to "l",
        "lit" to "l",
        "liter" to "l",
        "litre" to "l",
        "qua" to "qua",
        "trai" to "qua",
        "mieng" to "mieng",
        "cu" to "cu",
        "tep" to "tep",
        "nhanh" to "nhanh",
        "bia" to "bia",
        "thia canh" to "thia-canh",
        "thia-canh" to "thia-canh",
        "muong canh" to "thia-canh",
        "tbsp" to "thia-canh",
        "thia ca phe" to "thia-ca-phe",
        "thia-ca-phe" to "thia-ca-phe",
        "muong ca phe" to "thia-ca-phe",
        "tsp" to "thia-ca-phe",
    )

    fun toCanonicalCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val normalized = normalizeText(trimmed.replace('-', ' '))
        return aliases[normalized] ?: trimmed.lowercase(Locale.ROOT)
    }

    fun toDisplayLabel(unitCode: String): String {
        val trimmed = unitCode.trim()
        if (trimmed.isEmpty()) return ""
        val code = toCanonicalCode(trimmed)
        return displayLabels[code] ?: trimmed
    }

    private fun normalizeText(value: String): String =
        Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace(Regex("\\s+"), " ")
}
