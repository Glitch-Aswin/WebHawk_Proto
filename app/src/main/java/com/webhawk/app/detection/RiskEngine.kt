package com.webhawk.app.detection

import com.webhawk.app.logging.RedirectEvent

/**
 * RiskEngine
 *
 * Converts raw behavioral features into a numeric risk score using
 * the WebHawk formula defined in the project README.
 *
 * Local formula
 * ─────────────
 *   Risk = 2.0·RC + 1.5·UD + 1.2·S + 1.0·TLD − 0.5·AI
 *
 * Global fusion formula
 * ─────────────────────
 *   FinalRisk = 0.7·LocalRisk + 0.3·GlobalRisk
 *
 * A FinalRisk ≥ 5.0 triggers the user-visible warning.
 */
object RiskEngine {

    /**
     * Compute the local behavioral risk score for a redirect chain.
     *
     * @param chain Snapshot of the current redirect chain.
     * @return Non-negative risk score (higher → more suspicious).
     */
    fun computeLocalRisk(chain: List<RedirectEvent>): Double {
        val RC  = FeatureExtractor.redirectCount(chain).toDouble()
        val UD  = FeatureExtractor.uniqueDomains(chain).toDouble()
        val S   = FeatureExtractor.shortenerPresence(chain).toDouble()
        val TLD = FeatureExtractor.suspiciousTLD(chain).toDouble()
        val AI  = FeatureExtractor.averageInterval(chain)

        return 2.0 * RC +
               1.5 * UD +
               1.2 * S  +
               1.0 * TLD -
               0.5 * AI
    }

    /**
     * Fuse local and global (Firebase) risk scores.
     *
     * @param local  Score produced by [computeLocalRisk].
     * @param global Reputation score retrieved from Firebase (0.0 if unavailable).
     * @return Weighted final risk score.
     */
    fun finalRisk(local: Double, global: Double): Double =
        0.7 * local + 0.3 * global
}
