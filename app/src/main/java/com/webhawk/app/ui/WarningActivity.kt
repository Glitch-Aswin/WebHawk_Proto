package com.webhawk.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.webhawk.app.R
import com.webhawk.app.cloud.FirebaseReporter
import com.webhawk.app.detection.FeatureExtractor
import com.webhawk.app.logging.RedirectLogger

/**
 * WarningActivity
 *
 * Overlay screen shown when the risk score exceeds the threshold.
 *
 * Displays:
 *  • The computed risk score
 *  • The full redirect chain (domain → domain → …)
 *  • [Leave Page]     – clears the chain and closes the activity
 *  • [Continue Anyway] – reports the last URL to Firebase, then closes
 */
class WarningActivity : AppCompatActivity() {

    // ----------------------------------------------------------------
    // Companion – static launch helper
    // ----------------------------------------------------------------

    companion object {
        private const val EXTRA_CHAIN = "extra_chain"
        private const val EXTRA_RISK  = "extra_risk"

        /**
         * Start the warning screen from any context
         * (typically the AccessibilityService).
         */
        fun launch(
            context: Context,
            chain: List<String>,
            riskScore: Double
        ) {
            val intent = Intent(context, WarningActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putStringArrayListExtra(EXTRA_CHAIN, ArrayList(chain))
                putExtra(EXTRA_RISK, riskScore)
            }
            context.startActivity(intent)
        }
    }

    // ----------------------------------------------------------------
    // Lifecycle
    // ----------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_warning)

        val chain     = intent.getStringArrayListExtra(EXTRA_CHAIN) ?: arrayListOf()
        val riskScore = intent.getDoubleExtra(EXTRA_RISK, 0.0)

        // Bind views
        val tvRiskScore     = findViewById<TextView>(R.id.tvRiskScore)
        val tvRedirectChain = findViewById<TextView>(R.id.tvRedirectChain)
        val btnLeave        = findViewById<Button>(R.id.btnLeave)
        val btnContinue     = findViewById<Button>(R.id.btnContinue)

        // Populate data
        tvRiskScore.text     = String.format("%.1f", riskScore)
        tvRedirectChain.text = chain
            .map { FeatureExtractor.extractDomain(it).ifBlank { it } }
            .joinToString(" → ")

        // ── Leave Page ──────────────────────────────────────────────
        btnLeave.setOnClickListener {
            RedirectLogger.clear()
            finishAndRemoveTask()
        }

        // ── Continue Anyway ─────────────────────────────────────────
        btnContinue.setOnClickListener {
            // Optionally report the last destination to Firebase
            if (chain.isNotEmpty()) {
                val lastDomain = FeatureExtractor.extractDomain(chain.last())
                    .ifBlank { chain.last() }
                FirebaseReporter.reportUrl(lastDomain, riskScore)
            }
            RedirectLogger.clear()
            finish()
        }
    }
}
