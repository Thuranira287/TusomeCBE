package co.tusome.cbe.ui.subscription

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * A UX convenience, NOT the security mechanism — the actual enforcement is entirely
 * server-side (see backend/logic/AccessGate.kt). This just makes "your trial ended"
 * a clear redirect to the subscription screen instead of a generic error toast,
 * wherever in the app a gated call happens to fail. A single app-wide signal is
 * simpler and less error-prone than threading a paywall callback through every
 * screen individually — every ViewModel that calls a gated endpoint emits here on a
 * 402, and App.kt collects it once, in one place.
 */
object PaywallSignal {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events

    fun raise() { _events.tryEmit(Unit) }

    /** Ktor's default client throws ClientRequestException for non-2xx responses
     *  (expectSuccess defaults to true) — this checks specifically for 402 and raises
     *  the signal, returning true so callers can decide whether to also set a normal
     *  error message or skip it since the redirect is about to happen anyway. */
    fun handleIfPaymentRequired(e: Throwable): Boolean {
        val status = (e as? io.ktor.client.plugins.ClientRequestException)?.response?.status
        return if (status?.value == 402) { raise(); true } else false
    }
}
