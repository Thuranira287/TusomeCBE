package co.tusome.cbe.ui.discussion

import co.tusome.cbe.data.local.DiscussionCacheDao
import co.tusome.cbe.data.local.DiscussionThreadEntity
import co.tusome.cbe.data.remote.CreateThreadRequest
import co.tusome.cbe.data.remote.DiscussionThread
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.platform.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ThreadListUiState(
    val grade: String = "",
    val threads: List<DiscussionThread> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

class ThreadListViewModel(
    private val apiClient: TusomeApiClient,
    private val cacheDao: DiscussionCacheDao
) {
    private val scope = CoroutineScope(SupervisorJob())
    private val _state = MutableStateFlow(ThreadListUiState())
    val state: StateFlow<ThreadListUiState> = _state.asStateFlow()

    fun load(grade: String) {
        _state.value = _state.value.copy(grade = grade, isLoading = true)
        scope.launch {
            try {
                val threads = apiClient.listThreads(grade)
                cacheDao.upsertThreads(threads.map {
                    DiscussionThreadEntity(it.threadId, it.grade, it.subject, it.title, it.authorHandle, it.messageCount, it.createdAt, currentTimeMillis())
                })
                _state.value = _state.value.copy(threads = threads, isLoading = false)
            } catch (e: Exception) {
                // Offline fallback — show cached (already-approved-content) threads rather than a blank error screen
                val cached = cacheDao.threadsForGrade(grade).map {
                    DiscussionThread(it.threadId, it.grade, it.subject, it.title, it.authorHandle, it.messageCount, it.createdAt)
                }
                _state.value = _state.value.copy(threads = cached, isLoading = false, error = if (cached.isEmpty()) "Couldn't load discussions." else null)
            }
        }
    }

    fun createThread(subject: String, title: String, openingMessage: String, onCreated: (String) -> Unit) {
        scope.launch {
            try {
                val thread = apiClient.createThread(_state.value.grade, CreateThreadRequest(subject, title, openingMessage))
                onCreated(thread.threadId)
            } catch (e: Exception) {
                if (co.tusome.cbe.ui.subscription.PaywallSignal.handleIfPaymentRequired(e)) {
                    // no separate error text — the paywall redirect is the response
                } else {
                    _state.value = _state.value.copy(error = "Couldn't start a new discussion — try again.")
                }
            }
        }
    }
}
