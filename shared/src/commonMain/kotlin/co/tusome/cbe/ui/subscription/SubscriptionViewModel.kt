package co.tusome.cbe.ui.subscription

import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.domain.model.InitiatePaymentRequest
import co.tusome.cbe.domain.model.SubscriptionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SubscriptionUiState(
    /** Null while paying for someone else — a guardian has no meaningful "own"
     *  subscription state to show (AccessGate always lets GUARDIAN accounts through),
     *  so this stays unset in that mode rather than displaying something misleading. */
    val subscription: SubscriptionState? = null,
    /** Set when this screen was reached to pay for a linked learner (e.g. from the
     *  dashboard's lockout screen) rather than for the caller's own account. */
    val payingForLearnerProfileId: String? = null,
    val phoneNumber: String = "",
    val selectedProvider: String = "MPESA",
    val transactionId: String? = null,
    val paymentMessage: String? = null,
    val isInitiating: Boolean = false,
    val isPolling: Boolean = false,
    val error: String? = null
)

/**
 * The client side of the payment flow is deliberately thin: it initiates a payment,
 * then polls for a status the SERVER decides (via the provider's webhook resolving
 * it) — the client never marks itself "paid" locally. See AccessGate.kt for why that
 * boundary is the entire point of this feature's security model.
 */
class SubscriptionViewModel(private val apiClient: TusomeApiClient) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(SubscriptionUiState())
    val state: StateFlow<SubscriptionUiState> = _state.asStateFlow()

    /** Pass a non-null learnerProfileId when a guardian is unlocking a linked
     *  learner's account rather than paying for their own (guardians never have
     *  their own subscription — see docs/PAYMENTS.md's guardian model). */
    fun start(payingForLearnerProfileId: String? = null) {
        _state.value = SubscriptionUiState(payingForLearnerProfileId = payingForLearnerProfileId)
        if (payingForLearnerProfileId == null) loadStatus()
    }

    private fun loadStatus() {
        scope.launch {
            try {
                val response = apiClient.getSubscriptionStatus()
                _state.value = _state.value.copy(subscription = response.subscription)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Couldn't load subscription status.")
            }
        }
    }

    fun setPhoneNumber(phone: String) { _state.value = _state.value.copy(phoneNumber = phone) }
    fun selectProvider(provider: String) { _state.value = _state.value.copy(selectedProvider = provider) }

    fun pay() {
        val s = _state.value
        if (s.phoneNumber.isBlank()) {
            _state.value = s.copy(error = "Enter the phone number that will receive the payment prompt.")
            return
        }
        _state.value = s.copy(isInitiating = true, error = null, paymentMessage = null)
        scope.launch {
            try {
                val response = apiClient.initiatePayment(
                    InitiatePaymentRequest(s.selectedProvider, s.phoneNumber, payForLearnerProfileId = s.payingForLearnerProfileId)
                )
                _state.value = _state.value.copy(
                    isInitiating = false, transactionId = response.transactionId, paymentMessage = response.message
                )
                pollForCompletion(response.transactionId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isInitiating = false, error = "Couldn't start the payment — check your connection and try again.")
            }
        }
    }

    /**
     * Polls every 3 seconds for up to 2 minutes — matches roughly how long a learner
     * or teacher will realistically stand there watching their phone for the M-Pesa/
     * Airtel prompt. If it times out, the transaction is still PENDING server-side and
     * will resolve whenever the provider's callback actually arrives; the UI just
     * stops actively watching, it doesn't cancel anything.
     */
    private suspend fun pollForCompletion(transactionId: String) {
        _state.value = _state.value.copy(isPolling = true)
        repeat(40) {
            delay(3000)
            try {
                val status = apiClient.getPaymentStatus(transactionId)
                when (status.status) {
                    "COMPLETED" -> {
                        val message = if (_state.value.payingForLearnerProfileId != null)
                            "Payment received — this learner's access is restored." else "Payment received — thank you!"
                        _state.value = _state.value.copy(isPolling = false, subscription = status.subscription, paymentMessage = message)
                        return
                    }
                    "FAILED", "CANCELLED" -> {
                        _state.value = _state.value.copy(isPolling = false, error = "Payment wasn't completed — try again when you're ready.")
                        return
                    }
                    // PENDING — keep polling
                }
            } catch (e: Exception) {
                // Transient network hiccup during polling isn't worth surfacing as an
                // error — just try again next tick.
            }
        }
        _state.value = _state.value.copy(isPolling = false)
    }
}
