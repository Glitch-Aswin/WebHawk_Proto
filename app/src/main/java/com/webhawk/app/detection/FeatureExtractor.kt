package com.webhawk.app.detection

import com.webhawk.app.logging.RedirectEvent
import java.net.URI

/**
 * FeatureExtractor
 *
 * Computes individual behavioral features from a redirect chain.
 * All functions are stateless and operate on an immutable list snapshot.
 *
 * Feature set
 * ───────────
 *  RC  – Redirect Count          (Int)
 *  UD  – Unique Domain Count     (Int)
 *  S   – URL Shortener Presence  (0 or 1)
 *  TLD – Suspicious TLD          (0 or 1)
 *  AI  – Average Redirect Interval in seconds  (Double)
 */
object FeatureExtractor {

    // ----------------------------------------------------------------
    // Known URL-shortener domains
    // ----------------------------------------------------------------
    private val SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl",
        "ow.ly", "is.gd", "buff.ly", "adf.ly",
        "tiny.cc", "rb.gy", "short.io", "cutt.ly"
    )

    // ----------------------------------------------------------------
    // Top-level domains associated with abuse / free-hosting
    // ----------------------------------------------------------------
    private val SUSPICIOUS_TLDS = setOf(
        "xyz", "click", "top", "gq", "ml", "tk",
        "cf", "ga", "pw", "site", "online", "live"
    )

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    /**
     * Extract the host portion of a URL.
     * Returns an empty string on parse failure (never throws).
     */
    fun extractDomain(url: String): String {
        return try {
            val normalised = if (url.startsWith("http")) url else "https://$url"
            URI(normalised).host?.lowercase() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    // ----------------------------------------------------------------
    // Feature computations
    // ----------------------------------------------------------------

    /** RC – total number of URLs in the redirect chain. */
    fun redirectCount(chain: List<RedirectEvent>): Int = chain.size

    /** UD – number of distinct domains visited. */
    fun uniqueDomains(chain: List<RedirectEvent>): Int =
        chain.map { extractDomain(it.url) }.filter { it.isNotEmpty() }.toSet().size

    /**
     * S – returns 1 if any URL in the chain passes through a
     * well-known URL-shortening service, otherwise 0.
     */
    fun shortenerPresence(chain: List<RedirectEvent>): Int {
        for (event in chain) {
            if (extractDomain(event.url) in SHORTENERS) return 1
        }
        return 0
    }

    /**
     * TLD – returns 1 if any domain in the chain ends with a
     * TLD commonly associated with phishing / free-hosting, otherwise 0.
     */
    fun suspiciousTLD(chain: List<RedirectEvent>): Int {
        for (event in chain) {
            val tld = extractDomain(event.url).substringAfterLast(".")
            if (tld in SUSPICIOUS_TLDS) return 1
        }
        return 0
    }

    /**
     * AI – mean interval between consecutive redirects, in seconds.
     * Returns 0.0 for chains with fewer than two events.
     */
    fun averageInterval(chain: List<RedirectEvent>): Double {
        if (chain.size < 2) return 0.0
        val intervals = chain.zipWithNext { a, b -> b.timestamp - a.timestamp }
        return intervals.average() / 1_000.0
    }
}
