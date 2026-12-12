package com.queuewise.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.queuewise.app.data.QueueRepository
import com.queuewise.app.data.QueueRepositoryProvider
import com.queuewise.app.model.QueueCalculator
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Compact live status displayed on each service card on the Home screen.
 */
data class ServiceQueueSummary(
    val service: QueueService,
    val currentServingCode: String?,
    val waitingCount: Int
) {
    fun statusLine(): String {
        return when {
            currentServingCode != null && waitingCount > 0 ->
                "Serving $currentServingCode • $waitingCount waiting"
            currentServingCode != null ->
                "Serving $currentServingCode • 0 waiting"
            waitingCount > 0 ->
                "$waitingCount waiting • Not started yet"
            else ->
                "Queue empty"
        }
    }
}

/**
 * ViewModel for Screen 1 (Home Screen).
 * Observes all three services independently so Home cards reflect live Student & Staff changes.
 */
class HomeViewModel(
    repository: QueueRepository = QueueRepositoryProvider.instance
) : ViewModel() {

    val summaries: StateFlow<Map<QueueService, ServiceQueueSummary>> = combine(
        repository.observeTokensForService(QueueService.CANTEEN.id),
        repository.observeTokensForService(QueueService.LABORATORY.id),
        repository.observeTokensForService(QueueService.COLLEGE_OFFICE.id)
    ) { canteenTokens, labTokens, officeTokens ->
        mapOf(
            QueueService.CANTEEN to buildSummary(QueueService.CANTEEN, canteenTokens),
            QueueService.LABORATORY to buildSummary(QueueService.LABORATORY, labTokens),
            QueueService.COLLEGE_OFFICE to buildSummary(QueueService.COLLEGE_OFFICE, officeTokens)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QueueService.entries.associateWith {
            ServiceQueueSummary(service = it, currentServingCode = null, waitingCount = 0)
        }
    )

    private fun buildSummary(
        service: QueueService,
        tokens: List<com.queuewise.app.model.QueueToken>
    ): ServiceQueueSummary {
        val serving = QueueCalculator.findCurrentServingToken(service.id, tokens)
            ?.formattedCode(service)
        val waiting = tokens.count { it.status == TokenStatus.WAITING }
        return ServiceQueueSummary(
            service = service,
            currentServingCode = serving,
            waitingCount = waiting
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(QueueRepositoryProvider.instance) as T
            }
        }
    }
}
