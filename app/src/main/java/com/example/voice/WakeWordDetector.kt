package com.example.voice

import com.example.data.WakeWordEntity
import kotlin.math.max
import kotlin.math.min

data class WakeMatch(
    val wakeWord: WakeWordEntity,
    val matchedSpan: String,
    val trailingCommand: String,
    val score: Float
)

/**
 * Custom phrase wake-word detector using normalized sliding-window token matching
 * and Levenshtein similarity tuned by the user's sensitivity setting (0.2f..1.0f).
 */
object WakeWordDetector {

    fun detect(
        transcript: String,
        wakeWords: List<WakeWordEntity>,
        sensitivity: Float
    ): WakeMatch? {
        val cleaned = normalize(transcript)
        if (cleaned.isBlank() || wakeWords.isEmpty()) return null

        val tokens = cleaned.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        // Higher sensitivity => lower required similarity threshold.
        val threshold = (0.90f - (sensitivity.coerceIn(0.2f, 1.0f) - 0.2f) * 0.28f)
            .coerceIn(0.65f, 0.90f)

        var best: WakeMatch? = null

        for (wake in wakeWords) {
            if (!wake.isEnabled) continue
            val phrase = normalize(wake.phrase)
            val phraseTokens = phrase.split(' ').filter { it.isNotBlank() }
            if (phraseTokens.isEmpty()) continue

            // Fast exact prefix / substring check
            val exactIndex = cleaned.indexOf(phrase)
            if (exactIndex >= 0) {
                val trailing = cleaned.substring(exactIndex + phrase.length).trim()
                return WakeMatch(
                    wakeWord = wake,
                    matchedSpan = phrase,
                    trailingCommand = trailing,
                    score = 1.0f
                )
            }

            // Sliding window fuzzy match for minor STT slips (e.g., "hey villa" -> "hey vela")
            val windowSize = phraseTokens.size
            if (tokens.size >= windowSize) {
                for (start in 0..(tokens.size - windowSize)) {
                    val window = tokens.subList(start, start + windowSize).joinToString(" ")
                    val score = similarity(window, phrase)
                    if (score >= threshold && (best == null || score > best.score)) {
                        val trailing = tokens.drop(start + windowSize).joinToString(" ").trim()
                        best = WakeMatch(
                            wakeWord = wake,
                            matchedSpan = window,
                            trailingCommand = trailing,
                            score = score
                        )
                    }
                }
            } else {
                // Single-token partial similarity if user spoke just one word close to phrase
                val score = similarity(cleaned, phrase)
                if (score >= threshold && (best == null || score > best.score)) {
                    best = WakeMatch(
                        wakeWord = wake,
                        matchedSpan = cleaned,
                        trailingCommand = "",
                        score = score
                    )
                }
            }
        }

        return best
    }

    fun normalize(input: String): String =
        input
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun similarity(a: String, b: String): Float {
        if (a == b) return 1.0f
        if (a.isEmpty() || b.isEmpty()) return 0.0f
        val distance = levenshtein(a, b)
        val maxLen = max(a.length, b.length)
        return 1.0f - (distance.toFloat() / maxLen.toFloat())
    }

    private fun levenshtein(lhs: String, rhs: String): Int {
        val m = lhs.length
        val n = rhs.length
        val prev = IntArray(n + 1) { it }
        val curr = IntArray(n + 1)

        for (i in 1..m) {
            curr[0] = i
            val ca = lhs[i - 1]
            for (j in 1..n) {
                val cost = if (ca == rhs[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, n + 1)
        }
        return prev[n]
    }
}
