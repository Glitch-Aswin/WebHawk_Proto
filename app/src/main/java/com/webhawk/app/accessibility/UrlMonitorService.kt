package com.webhawk.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import com.webhawk.app.cloud.FirebaseReporter
import com.webhawk.app.detection.RiskEngine
import com.webhawk.app.logging.RedirectLogger
import com.webhawk.app.ui.WarningActivity

/**
 * UrlMonitorService
 *
 * Monitors Chrome's URL bar using Android AccessibilityService.
 * Every URL change is logged as a redirect event, and the cumulative
 * risk score is evaluated after each change. If the score exceeds
 * RISK_THRESHOLD a warning screen is launched.
 */
class UrlMonitorService : AccessibilityService() {

    companion object {
        private const val CHROME_PACKAGE  = "com.android.chrome"
        private const val URL_BAR_ID      = "com.android.chrome:id/url_bar"
        private const val RISK_THRESHOLD  = 5.0
    }

    private var lastUrl: String = ""

    // ----------------------------------------------------------------
    // Lifecycle
    // ----------------------------------------------------------------

    override fun onServiceConnected() {
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = (AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                    or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            feedbackType     = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100L
            packageNames     = arrayOf(CHROME_PACKAGE)
        }
    }

    // ----------------------------------------------------------------
    // Event handling
    // ----------------------------------------------------------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName != CHROME_PACKAGE) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val root = rootInActiveWindow ?: return

        val urlNodes = root.findAccessibilityNodeInfosByViewId(URL_BAR_ID)
        if (urlNodes.isNullOrEmpty()) return

        val url = urlNodes[0].text?.toString()?.trim() ?: return
        if (url.isBlank() || url == lastUrl) return

        lastUrl = url
        RedirectLogger.log(url)

        evaluateRisk()
    }

    override fun onInterrupt() {
        RedirectLogger.clear()
    }

    // ----------------------------------------------------------------
    // Risk evaluation
    // ----------------------------------------------------------------

    private fun evaluateRisk() {
        val chain = RedirectLogger.chain.toList()   // snapshot

        val localRisk = RiskEngine.computeLocalRisk(chain)

        // Attempt to fuse with global reputation for the final URL
        val lastDomain = chain.lastOrNull()?.url ?: return

        FirebaseReporter.fetchGlobalRisk(lastDomain) { globalRisk ->
            val finalRisk = RiskEngine.finalRisk(localRisk, globalRisk)

            if (finalRisk >= RISK_THRESHOLD) {
                WarningActivity.launch(
                    context   = this,
                    chain     = chain.map { it.url },
                    riskScore = finalRisk
                )
            }
        }
    }
}
