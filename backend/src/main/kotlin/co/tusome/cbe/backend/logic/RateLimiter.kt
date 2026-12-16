package co.tusome.cbe.backend.logic

import java.util.concurrent.ConcurrentHashMap

/**
 * Fixed-window rate limiter, in-memory, per-key (caller passes remote host as the
 * key). Good enough for a single-process deployment matching Store's own documented
 * scope — the same "swap before scaling past one instance" caveat applies: a real
 * multi-instance deployment needs this backed by Redis or similar shared state, or a
 * reverse-proxy/API-gateway level rate limiter instead. This exists specifically to
 * blunt brute-force password guessing against /auth/login and credential-stuffing
 * against /auth/signup — not as a general-purpose API throttle.
 */
class RateLimiter(private val maxAttempts: Int, private val windowMillis: Long) {
    private data class Window(var count: Int, var windowStartMillis: Long)
    private val attempts = ConcurrentHashMap<String, Window>()

    /** Returns true if the call is allowed; false if the key has exceeded the limit for this window. */
    fun tryAcquire(key: String): Boolean {
        val now = System.currentTimeMillis()
        val window = attempts.compute(key) { _, existing ->
            if (existing == null || now - existing.windowStartMillis > windowMillis) {
                Window(count = 1, windowStartMillis = now)
            } else {
                existing.count++
                existing
            }
        }!!
        return window.count <= maxAttempts
    }
}
