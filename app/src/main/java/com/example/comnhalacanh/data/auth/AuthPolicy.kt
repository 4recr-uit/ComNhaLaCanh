package com.example.comnhalacanh.data.auth

/** Mirrors backend internal/auth/policy.go; both are tested against auth-policy.json. */
object AuthPolicy {
    const val MIN_PASSWORD_LENGTH = 15
    const val MAX_PASSWORD_LENGTH = 128
    const val MAX_DISPLAY_NAME_LENGTH = 100
    const val MAX_EMAIL_LENGTH = 254
    const val ACCESS_TOKEN_SECONDS = 900
    const val SESSION_SECONDS = 30 * 24 * 60 * 60
    const val VERIFICATION_SECONDS = 600
    const val REGISTRATION_SECONDS = 1800
    const val RESEND_SECONDS = 60
    const val MAX_VERIFICATION_ATTEMPTS = 5

    private val emailPattern = Regex("""^[A-Za-z0-9!#${'$'}%&'*+/=?^_`{|}~.-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+${'$'}""")
    // Unicode White_Space, matching Go strings.TrimSpace (not Kotlin's broader trim()).
    fun trim(value: String): String = value.trim { c ->
        c in '\u0009'..'\u000d' || c == '\u0020' || c == '\u0085' || c == '\u00a0' ||
            c == '\u1680' || c in '\u2000'..'\u200a' || c == '\u2028' || c == '\u2029' ||
            c == '\u202f' || c == '\u205f' || c == '\u3000'
    }
    fun normalizeEmail(value: String): String = trim(value).lowercase(java.util.Locale.ROOT)
    fun codePoints(value: String): Int = value.codePointCount(0, value.length)
    fun validUnicode(value: String): Boolean {
        var index = 0
        while (index < value.length) {
            val c = value[index++]
            if (Character.isHighSurrogate(c)) {
                if (index == value.length || !Character.isLowSurrogate(value[index++])) return false
            } else if (Character.isLowSurrogate(c)) return false
        }
        return true
    }
    fun validEmail(value: String): Boolean {
        val email = trim(value)
        if (email.length > MAX_EMAIL_LENGTH || !emailPattern.matches(email)) return false
        val local = email.substringBefore('@')
        return local.length <= 64 && !local.startsWith('.') && !local.endsWith('.') && ".." !in local &&
            email.substringAfter('@').split('.').all { it.length <= 63 }
    }
    fun validName(value: String): Boolean = validUnicode(value) &&
        codePoints(trim(value)) in 1..MAX_DISPLAY_NAME_LENGTH && value.none { Character.isISOControl(it) }
}
