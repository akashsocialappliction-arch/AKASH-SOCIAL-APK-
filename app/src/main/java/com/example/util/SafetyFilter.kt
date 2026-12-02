package com.example.util

import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

/**
 * AKASH SOCIAL — Trust, Safety & Anti-Spam Protection Engine
 *
 * Provides real-time detection for:
 * 1. Rapid repeated spam messages & burst rate-limits
 * 2. Deceptive / phishing links and unauthorized URL shorteners
 * 3. Harmful, abusive, harassing, or fraudulent language
 * 4. Fake engagement and automated task progress exploitation
 */
object SafetyFilter {

    private val suspiciousLinkPattern = Pattern.compile(
        "(?i)\\b(https?://|www\\.)[a-z0-9.\\-_/]*(free[-_]?crypto|claim[-_]?reward|giftcard[-_]?free|account[-_]?verify|hack[-_]?followers|tinyurl\\.com|bit\\.ly|t\\.co|free-gems|free-reels|login[-_]?verify|update[-_]?pass)[a-z0-9/_.~#%&?=-]*",
        Pattern.CASE_INSENSITIVE
    )

    private val severeHateSpeechWords = listOf(
        "kill yourself", "kys", "die bitch", "hate speech", "terrorist act", "bomb threat",
        "scammer alert", "fake giveaway", "send money to", "credit card hack", "atm pin"
    )

    // Rate-limiting memory maps: userId -> list of epoch timestamps
    private val userMessageTimestamps = ConcurrentHashMap<String, MutableList<Long>>()
    private val userLastMessageTexts = ConcurrentHashMap<String, String>()
    private val userReportTimestamps = ConcurrentHashMap<String, MutableList<Long>>()

    sealed class SafetyCheckResult {
        object Passed : SafetyCheckResult()
        data class Rejected(val reason: String, val category: String) : SafetyCheckResult()
    }

    /**
     * Validates a message before sending.
     * Checks rate limits, duplicate spam text, suspicious links, and harmful language.
     */
    fun validateDirectMessage(senderId: String, text: String): SafetyCheckResult {
        val trimmed = text.trim()
        val now = System.currentTimeMillis()

        // 1. Empty check
        if (trimmed.isEmpty()) {
            return SafetyCheckResult.Passed
        }

        // 2. Anti-Spam: Rate-limiting (>5 messages in 5 seconds)
        val timestamps = userMessageTimestamps.computeIfAbsent(senderId) { mutableListOf() }
        synchronized(timestamps) {
            timestamps.removeAll { now - it > 5000L } // Keep within 5s window
            if (timestamps.size >= 5) {
                return SafetyCheckResult.Rejected(
                    reason = "You are sending messages too quickly. Please pause for a moment to prevent spam.",
                    category = "RATE_LIMIT"
                )
            }
            timestamps.add(now)
        }

        // 3. Repeated identical message spam
        val lastText = userLastMessageTexts[senderId]
        if (lastText != null && lastText.equals(trimmed, ignoreCase = true)) {
            val countInWindow = synchronized(timestamps) { timestamps.count { now - it < 3000L } }
            if (countInWindow >= 3) {
                return SafetyCheckResult.Rejected(
                    reason = "Repeated identical messages detected. Please do not flood conversations.",
                    category = "REPEATED_SPAM"
                )
            }
        }
        userLastMessageTexts[senderId] = trimmed

        // 4. Suspicious Links Detection
        if (containsSuspiciousLink(trimmed)) {
            return SafetyCheckResult.Rejected(
                reason = "Message contains an unverified or potentially deceptive link. To protect community safety, external phishing or deceptive URLs are restricted.",
                category = "SUSPICIOUS_LINK"
            )
        }

        // 5. Harmful / Abusive Language Detection
        val harmfulCategory = detectHarmfulContent(trimmed)
        if (harmfulCategory != null) {
            return SafetyCheckResult.Rejected(
                reason = "Message flagged for harmful or abusive content ($harmfulCategory). AKASH SOCIAL maintains a respectful, creator-friendly space.",
                category = "HARMFUL_CONTENT"
            )
        }

        return SafetyCheckResult.Passed
    }

    /**
     * Validates comment text before publishing.
     */
    fun validateComment(authorId: String, text: String): SafetyCheckResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return SafetyCheckResult.Passed

        if (containsSuspiciousLink(trimmed)) {
            return SafetyCheckResult.Rejected(
                reason = "Comments cannot contain external suspicious links or unverified redirects.",
                category = "SUSPICIOUS_LINK"
            )
        }

        val harmfulCategory = detectHarmfulContent(trimmed)
        if (harmfulCategory != null) {
            return SafetyCheckResult.Rejected(
                reason = "Comment flagged for violating community guidelines ($harmfulCategory).",
                category = "HARMFUL_CONTENT"
            )
        }

        return SafetyCheckResult.Passed
    }

    /**
     * Checks if a user is submitting reports too rapidly.
     * Limits to max 5 reports per minute per user.
     */
    fun canSubmitReport(reporterId: String): Boolean {
        val now = System.currentTimeMillis()
        val timestamps = userReportTimestamps.computeIfAbsent(reporterId) { mutableListOf() }
        synchronized(timestamps) {
            timestamps.removeAll { now - it > 60000L } // 1 minute window
            if (timestamps.size >= 5) {
                return false
            }
            timestamps.add(now)
            return true
        }
    }

    /**
     * Scans text for suspicious/phishing links.
     */
    fun containsSuspiciousLink(text: String): Boolean {
        val matcher = suspiciousLinkPattern.matcher(text)
        return matcher.find()
    }

    /**
     * Scans text for severe abusive, threatening, or fraudulent terms.
     */
    fun detectHarmfulContent(text: String): String? {
        val lower = text.lowercase()
        for (keyword in severeHateSpeechWords) {
            if (lower.contains(keyword)) {
                return "Severe Violation"
            }
        }
        return null
    }

    /**
     * Validates if reach or fans growth is organic.
     * Prevents artificial bulk inflation.
     */
    fun isGenuineEngagement(delta: Long, maxAllowedPerAction: Long = 1000L): Boolean {
        return delta in 1..maxAllowedPerAction
    }
}
