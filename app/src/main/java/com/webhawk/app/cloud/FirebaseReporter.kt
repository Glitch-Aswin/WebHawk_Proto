package com.webhawk.app.cloud

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

/**
 * FirebaseReporter
 *
 * Provides two-way integration with Cloud Firestore:
 *
 *  [reportUrl]       – upload a flagged domain + risk score so the
 *                      global reputation database grows over time.
 *
 *  [fetchGlobalRisk] – query the average community-reported risk
 *                      score for a given domain (used by RiskEngine
 *                      to compute the final fused score).
 *
 * Collection schema (flagged_urls)
 * ────────────────────────────────
 *  domain    : String   – e.g. "fake-login.site"
 *  risk      : Double   – local risk score at time of reporting
 *  timestamp : Long     – epoch millis
 */
object FirebaseReporter {

    private const val TAG        = "FirebaseReporter"
    private const val COLLECTION = "flagged_urls"
    private const val FIELD_DOMAIN    = "domain"
    private const val FIELD_RISK      = "risk"
    private const val FIELD_TIMESTAMP = "timestamp"

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // ----------------------------------------------------------------
    // Write
    // ----------------------------------------------------------------

    /**
     * Asynchronously add a flagged domain to Firestore.
     * Errors are logged but never crash the app.
     */
    fun reportUrl(domain: String, risk: Double) {
        if (domain.isBlank()) return

        val data = mapOf(
            FIELD_DOMAIN    to domain,
            FIELD_RISK      to risk,
            FIELD_TIMESTAMP to System.currentTimeMillis()
        )

        db.collection(COLLECTION)
            .add(data)
            .addOnSuccessListener { ref ->
                Log.d(TAG, "Reported [$domain] risk=$risk  id=${ref.id}")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to report [$domain]: ${e.message}")
            }
    }

    // ----------------------------------------------------------------
    // Read
    // ----------------------------------------------------------------

    /**
     * Fetch the average community risk score for [domain].
     * Invokes [onResult] on the calling thread with a value in [0, ∞).
     * Returns 0.0 if no reports exist or if the query fails.
     */
    fun fetchGlobalRisk(domain: String, onResult: (Double) -> Unit) {
        if (domain.isBlank()) {
            onResult(0.0)
            return
        }

        db.collection(COLLECTION)
            .whereEqualTo(FIELD_DOMAIN, domain)
            .orderBy(FIELD_TIMESTAMP, Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.isEmpty) {
                    onResult(0.0)
                    return@addOnSuccessListener
                }

                val avg = snapshot.documents
                    .mapNotNull { it.getDouble(FIELD_RISK) }
                    .average()
                    .takeIf { !it.isNaN() } ?: 0.0

                Log.d(TAG, "Global risk for [$domain] = $avg  (n=${snapshot.size()})")
                onResult(avg)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "fetchGlobalRisk failed for [$domain]: ${e.message}")
                onResult(0.0)
            }
    }
}
