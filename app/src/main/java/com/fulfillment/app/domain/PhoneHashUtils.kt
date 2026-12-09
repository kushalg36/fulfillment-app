package com.fulfillment.app.domain

import java.security.MessageDigest

/**
 * Privacy-preserving phone number normalizer and SHA-256 hasher so raw phone numbers
 * are never uploaded to Supabase when matching Contacts on the leaderboard.
 */
object PhoneHashUtils {

    fun normalize(rawPhone: String): String = LeaderboardSorter.normalizePhone(rawPhone)

    fun sha256NormalizedPhone(rawPhone: String): String {
        val normalized = normalize(rawPhone)
        if (normalized.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
