package com.webhawk.app.logging

/**
 * Immutable snapshot of a single URL navigation event.
 */
data class RedirectEvent(
    val url: String,
    val timestamp: Long
)

/**
 * RedirectLogger
 *
 * In-memory singleton that accumulates the current redirect chain
 * for the active browser session. Call [clear] when the user leaves
 * the suspicious page or a new top-level navigation begins.
 */
object RedirectLogger {

    /** Live redirect chain for the current session. */
    val chain: MutableList<RedirectEvent> = mutableListOf()

    /**
     * Append a new URL observation to the chain.
     * @param url Raw URL string captured from the browser URL bar.
     */
    fun log(url: String) {
        chain.add(
            RedirectEvent(
                url       = url,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    /** Reset the chain (e.g. after the user leaves the dangerous page). */
    fun clear() {
        chain.clear()
    }

    /** Read-only snapshot used for risk evaluation. */
    fun snapshot(): List<RedirectEvent> = chain.toList()
}
