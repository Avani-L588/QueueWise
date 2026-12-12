package com.queuewise.app.data

import com.queuewise.app.model.QueueService
import com.queuewise.app.model.QueueSession
import com.queuewise.app.model.QueueToken
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Contract for queue operations.
 * In Milestones 2-3 this is backed by an in-memory store; in Milestone 4
 * it will be backed by Room Database without changing ViewModels or UI.
 */
interface QueueRepository {
    fun observeTokensForService(serviceId: String): Flow<List<QueueToken>>
    fun observeSessionForService(serviceId: String): Flow<QueueSession>
    suspend fun generateToken(service: QueueService): QueueToken
}

/**
 * Single-device in-memory implementation used before Room Database is wired in Milestone 4.
 * Keeps completely separate token lists and counters for each QueueService.
 */
class InMemoryQueueRepository : QueueRepository {

    private val mutex = Mutex()
    private var nextTokenId = 1L

    private val tokensFlow = MutableStateFlow<List<QueueToken>>(emptyList())
    private val sessionsFlow = MutableStateFlow(
        QueueService.entries.associate { service ->
            service.id to QueueSession(
                serviceId = service.id,
                currentServingToken = null,
                nextTokenNumber = 1,
                isActive = true
            )
        }
    )

    override fun observeTokensForService(serviceId: String): Flow<List<QueueToken>> {
        return tokensFlow.map { allTokens ->
            allTokens
                .filter { it.serviceId == serviceId }
                .sortedBy { it.tokenNumber }
        }
    }

    override fun observeSessionForService(serviceId: String): Flow<QueueSession> {
        return sessionsFlow.map { sessions ->
            sessions[serviceId] ?: QueueSession(
                serviceId = serviceId,
                currentServingToken = null,
                nextTokenNumber = 1
            )
        }
    }

    override suspend fun generateToken(service: QueueService): QueueToken {
        return mutex.withLock {
            val currentSessions = sessionsFlow.value.toMutableMap()
            val session = currentSessions[service.id] ?: QueueSession(
                serviceId = service.id,
                currentServingToken = null,
                nextTokenNumber = 1
            )

            val assignedNumber = session.nextTokenNumber
            val newToken = QueueToken(
                tokenId = nextTokenId++,
                serviceId = service.id,
                tokenNumber = assignedNumber,
                status = TokenStatus.WAITING,
                createdAt = System.currentTimeMillis()
            )

            currentSessions[service.id] = session.copy(
                nextTokenNumber = assignedNumber + 1
            )

            tokensFlow.value = tokensFlow.value + newToken
            sessionsFlow.value = currentSessions
            newToken
        }
    }
}

/**
 * Provides a single shared repository instance across screens in Local Demo Mode.
 */
object QueueRepositoryProvider {
    val instance: QueueRepository by lazy { InMemoryQueueRepository() }
}
