package com.queuewise.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.queuewise.app.data.CallNextResult
import com.queuewise.app.data.CompleteTokenResult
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
 * Immutable UI state rendered by StaffQueueScreen.
 */
data class StaffQueueUiState(
    val selectedService: QueueService = QueueService.CANTEEN,
    val currentServingToken: QueueToken? = null,
    val nextWaitingToken: QueueToken? = null,
    val waitingTokens: List<QueueToken> = emptyList(),
    val completedCount: Int = 0,
    val isProcessing: Boolean = false,
    val feedbackMessage: String? = null
) {
    val canCallNext: Boolean get() = !isProcessing && nextWaitingToken != null
    val canCompleteCurrent: Boolean get() = !isProcessing && currentServingToken != null
}

/**
 * ViewModel for Screen 3 (Staff Queue Management).
 * Observes the selected service's queue and handles Call Next and Complete Token actions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StaffViewModel(
    private val repository: QueueRepository = QueueRepositoryProvider.instance,
    initialService: QueueService = QueueService.CANTEEN
) : ViewModel() {

    private val selectedServiceFlow = MutableStateFlow(initialService)
    private val isProcessingFlow = MutableStateFlow(false)
    private val feedbackMessageFlow = MutableStateFlow<String?>(null)

    private val tokensForSelectedService = selectedServiceFlow.flatMapLatest { service ->
        repository.observeTokensForService(service.id)
    }

    val uiState: StateFlow<StaffQueueUiState> = combine(
        selectedServiceFlow,
        tokensForSelectedService,
        isProcessingFlow,
        feedbackMessageFlow
    ) { service, tokens, isProcessing, feedback ->
        val serving = QueueCalculator.findCurrentServingToken(service.id, tokens)
        val waiting = tokens.filter { it.status == TokenStatus.WAITING }
        val completed = tokens.count { it.status == TokenStatus.COMPLETED }

        StaffQueueUiState(
            selectedService = service,
            currentServingToken = serving,
            nextWaitingToken = waiting.firstOrNull(),
            waitingTokens = waiting,
            completedCount = completed,
            isProcessing = isProcessing,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StaffQueueUiState(selectedService = initialService)
    )

    fun selectService(service: QueueService) {
        if (selectedServiceFlow.value != service) {
            selectedServiceFlow.value = service
            feedbackMessageFlow.value = null
        }
    }

    fun callNext() {
        if (isProcessingFlow.value) return
        isProcessingFlow.value = true
        val service = selectedServiceFlow.value

        viewModelScope.launch {
            try {
                when (val result = repository.callNext(service)) {
                    is CallNextResult.Advanced -> {
                        val nextCode = result.nowServingToken.formattedCode(service)
                        val prev = result.completedToken?.formattedCode(service)
                        feedbackMessageFlow.value = if (prev != null) {
                            "Completed $prev. Now serving $nextCode."
                        } else {
                            "Now serving $nextCode."
                        }
                    }
                    CallNextResult.QueueEmpty -> {
                        feedbackMessageFlow.value =
                            "No waiting tokens in ${service.displayName} queue."
                    }
                }
            } finally {
                isProcessingFlow.value = false
            }
        }
    }

    fun completeCurrentToken() {
        if (isProcessingFlow.value) return
        isProcessingFlow.value = true
        val service = selectedServiceFlow.value

        viewModelScope.launch {
            try {
                when (val result = repository.completeCurrentToken(service)) {
                    is CompleteTokenResult.Completed -> {
                        feedbackMessageFlow.value =
                            "Completed token ${result.token.formattedCode(service)}."
                    }
                    CompleteTokenResult.NoServingToken -> {
                        feedbackMessageFlow.value =
                            "No token is currently being served for ${service.displayName}."
                    }
                }
            } finally {
                isProcessingFlow.value = false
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
                    return StaffViewModel(
                        repository = QueueRepositoryProvider.instance,
                        initialService = initialService
                    ) as T
                }
            }
        }
    }
}
