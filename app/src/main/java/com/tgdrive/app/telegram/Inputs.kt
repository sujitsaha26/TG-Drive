package com.tgdrive.app.telegram

/** The two values from my.telegram.org that identify this app to Telegram. */
data class ApiCredentials(val apiId: Int, val apiHash: String)

object ApiCredentialsParser {
    private val HASH = Regex("^[0-9a-f]{32}$")

    /** Returns null unless api_id is a positive number and api_hash is 32 hex characters. */
    fun parse(idText: String, hashText: String): ApiCredentials? {
        val id = idText.trim().toIntOrNull()?.takeIf { it > 0 } ?: return null
        val hash = hashText.trim().lowercase()
        return if (HASH.matches(hash)) ApiCredentials(id, hash) else null
    }
}

object PhoneNumbers {
    /**
     * Telegram needs the international format. Returns the digits (country code first), or null if the
     * text does not start with "+" or does not hold 7 to 15 digits.
     */
    fun normalize(input: String): String? {
        val text = input.trim()
        if (!text.startsWith("+")) return null
        val digits = text.filter { it.isDigit() }
        return if (digits.length in 7..15) digits else null
    }
}
