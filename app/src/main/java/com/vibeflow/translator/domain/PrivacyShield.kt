package com.vibeflow.translator.domain

/**
 * Fast local regex privacy shield run strictly on-device before any text is sent
 * to external AI engines (Gemini or Groq).
 */
object PrivacyShield {

    data class ScanResult(
        val isBlocked: Boolean,
        val matchedCategories: List<String>
    ) {
        fun warningMessage(): String {
            val summary = matchedCategories.joinToString("/")
            return "Privacy Shield: Sensitive info ($summary) blocked from AI"
        }
    }

    private val otpKeywordRegex = Regex(
        pattern = """(?i)\b(?:otp|one[\s\-]?time[\s\-]?pass(?:word|code)?|verification[\s\-]?code|security[\s\-]?code|login[\s\-]?code|auth[\s\-]?code|mpin|cvv|pin|code|verify)\b[^\d]{0,24}\b\d{4,8}\b""",
    )

    private val otpTrailingRegex = Regex(
        pattern = """(?i)\b\d{4,8}\b[^\w]{0,16}\b(?:is\s+your|otp|verification|code|pin|mpin|cvv)\b"""
    )

    // Matches UPI VPAs (e.g. rohit@okicici, 9876543210@ybl, name@paytm) while avoiding standard emails with dots in domain.
    private val upiRegex = Regex(
        pattern = """(?<![a-zA-Z0-9._%+\-])[a-zA-Z0-9.\-_]{2,64}@[a-zA-Z]{2,32}(?![.\w])"""
    )

    private val indianPhoneRegex = Regex(
        pattern = """(?<!\d)(?:\+91[\s\-]?|91[\s\-])?[6-9]\d{4}[\s\-]?\d{5}(?!\d)"""
    )

    private val intlPhoneRegex = Regex(
        pattern = """(?<!\d)\+\d{1,3}[\s\-]?\d{3,5}[\s\-]?\d{4,7}(?!\d)"""
    )

    private val cardCandidateRegex = Regex(
        pattern = """(?<!\d)(?:\d[ \-]?){13,19}(?!\d)"""
    )

    private val passwordShareRegex = Regex(
        pattern = """(?i)\b(?:password|passwd|pwd|passcode|netbanking\s+pin|atm\s+pin)\b\s*(?:is|=|:|-|→)\s*\S{4,}"""
    )

    private val ignoredCommonHandles = setOf(
        "gmail", "yahoo", "outlook", "hotmail", "icloud", "proton", "live", "msn"
    )

    fun scan(text: String): ScanResult {
        if (text.isBlank()) return ScanResult(isBlocked = false, matchedCategories = emptyList())

        val hits = linkedSetOf<String>()

        if (otpKeywordRegex.containsMatchIn(text) || otpTrailingRegex.containsMatchIn(text)) {
            hits.add("OTP")
        }

        if (passwordShareRegex.containsMatchIn(text)) {
            hits.add("Password")
        }

        val hasUpi = upiRegex.findAll(text).any { match ->
            val domain = match.value.substringAfter('@').lowercase()
            domain !in ignoredCommonHandles
        }
        if (hasUpi) {
            hits.add("UPI")
        }

        val hasCard = cardCandidateRegex.findAll(text).any { match ->
            val digits = match.value.filter { it.isDigit() }
            digits.length in 13..19 && passesLuhnCheck(digits)
        }
        if (hasCard) {
            hits.add("Card")
        } else if (indianPhoneRegex.containsMatchIn(text) || intlPhoneRegex.containsMatchIn(text)) {
            hits.add("Number")
        }

        return ScanResult(
            isBlocked = hits.isNotEmpty(),
            matchedCategories = hits.toList()
        )
    }

    private fun passesLuhnCheck(digits: String): Boolean {
        var sum = 0
        var doubleDigit = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (doubleDigit) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleDigit = !doubleDigit
        }
        return sum % 10 == 0
    }
}
