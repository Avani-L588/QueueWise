package com.queuewise.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.queuewise.app.data.QueueRepository
import com.queuewise.app.data.QueueRepositoryProvider
import com.queuewise.app.model.QueueCalculator
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.QueueToken
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Immutable UI state rendered by StudentTokenScreen.
 */
data class StudentQueueUiState(
    val selectedService: QueueService = QueueService.CANTEEN,
    val serviceTokens: List<QueueToken> = emptyList(),
    val trackedToken: QueueToken? = null,
    val currentServingToken: QueueToken? = null,
    val waitingPosition: Int = 0,
    val tokensAhead: Int = 0,
    val totalWaitingCount: Int = 0,
    val isGenerating: Boolean = false,
    val feedbackMessage: String? = null
)

/**
 * ViewModel for Screen 2 (Student Token Screen).
 * Exposes a reactive StateFlow combining the selected service, tracked token,
 * and live queue calculations from the repository.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StudentViewModel(
    private val repository: QueueRepository = QueueRepositoryProvider.instance,
    initialService: QueueService = QueueService.CANTEEN
) : ViewModel() {

    private val selectedServiceFlow = MutableStateFlow(initialService)
    private val trackedTokenIdsByService = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val isGeneratingFlow = MutableStateFlow(false)
    private val feedbackMessageFlow = MutableStateFlow<String?>(null)

    private val tokensForSelectedService = selectedServiceFlow.flatMapLatest { service ->
        repository.observeTokensForService(service.id)
    }

    val uiState: StateFlow<StudentQueueUiState> = combine(
        selectedServiceFlow,
        tokensForSelectedService,
        trackedTokenIdsByService,
        isGeneratingFlow,
        feedbackMessageFlow
    ) { service, tokens, trackedIds, isGenerating, feedback ->
        val preferredId = trackedIds[service.id]
        val tracked = tokens.firstOrNull { it.tokenId == preferredId }
            ?: tokens.lastOrNull { it.status != TokenStatus.COMPLETED }
            ?: tokens.lastOrNull()

        val serving = QueueCalculator.findCurrentServingToken(service.id, tokens)
        val waitingPos = QueueCalculator.calculateWaitingPosition(tracked, tokens)
        val ahead = QueueCalculator.calculateTokensAhead(tracked, tokens)
        val waitingCount = tokens.count { it.status == TokenStatus.WAITING }

        StudentQueueUiState(
            selectedService = service,
            serviceTokens = tokens,
            trackedToken = tracked,
            currentServingToken = serving,
            waitingPosition = waitingPos,
            tokensAhead = ahead,
            totalWaitingCount = waitingCount,
            isGenerating = isGenerating,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudentQueueUiState(selectedService = initialService)
    )

    fun selectService(service: QueueService) {
        if (selectedServiceFlow.value != service) {
            selectedServiceFlow.value = service
            feedbackMessageFlow.value = null
        }
    }

    fun trackToken(tokenId: Long) {
        val serviceId = selectedServiceFlow.value.id
        trackedTokenIdsByService.value = trackedTokenIdsByService.value + (serviceId to tokenId)
    }

    fun generateToken() {
        if (isGeneratingFlow.value) return
        isGeneratingFlow.value = true
        val service = selectedServiceFlow.value

        viewModelScope.launch {
            try {
                val created = repository.generateToken(service)
                trackedTokenIdsByService.value =
                    trackedTokenIdsByService.value + (service.id to created.tokenId)
                feedbackMessageFlow.value =
                    "Generated token ${created.formattedCode(service)} for ${service.displayName}."
            } finally {
                isGeneratingFlow.value = false
            }
        }
    }

    fun clearFeedback() {
        feedbackMessageFlow.value = null
    }

    companion object {
        fun factory(initialService: QueueService): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StudentViewModel(
                        repository = QueueRepositoryProvider.instance,
                        initialService = initialService
                    ) as T
                }
            }
        }
    }
}
