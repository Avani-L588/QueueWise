package com.queuewise.app.data

import android.content.Context
import com.queuewise.app.data.local.QueueWiseDatabase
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
 * Result of a staff "Call Next" action so the UI can show accurate feedback.
 */
sealed class CallNextResult {
    data class Advanced(
        val completedToken: QueueToken?,
        val nowServingToken: QueueToken
    ) : CallNextResult()

    data object QueueEmpty : CallNextResult()
}

/**
 * Result of a staff "Complete Current Token" action.
 */
sealed class CompleteTokenResult {
    data class Completed(val token: QueueToken) : CompleteTokenResult()
    data object NoServingToken : CompleteTokenResult()
}

/**
 * Contract for queue operations.
 * In Milestones 2-3 this is backed by an in-memory store; in Milestone 4
 * it will be backed by Room Database without changing ViewModels or UI.
 */
interface QueueRepository {
    fun observeTokensForService(serviceId: String): Flow<List<QueueToken>>
    fun observeSessionForService(serviceId: String): Flow<QueueSession>
    suspend fun generateToken(service: QueueService): QueueToken
    suspend fun callNext(service: QueueService): CallNextResult
    suspend fun completeCurrentToken(service: QueueService): CompleteTokenResult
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

    override suspend fun callNext(service: QueueService): CallNextResult {
        return mutex.withLock {
            val allTokens = tokensFlow.value
            val nextWaiting = allTokens
                .filter { it.serviceId == service.id && it.status == TokenStatus.WAITING }
                .minByOrNull { it.tokenNumber }
                ?: return@withLock CallNextResult.QueueEmpty

            val currentServing = allTokens.firstOrNull {
                it.serviceId == service.id && it.status == TokenStatus.NOW_SERVING
            }

            // Enforce forward-only transitions before updating tokens
            if (!nextWaiting.status.canTransitionTo(TokenStatus.NOW_SERVING)) {
                return@withLock CallNextResult.QueueEmpty
            }
            if (currentServing != null && !currentServing.status.canTransitionTo(TokenStatus.COMPLETED)) {
                return@withLock CallNextResult.QueueEmpty
            }

            val completedToken = currentServing?.copy(status = TokenStatus.COMPLETED)
            val promotedToken = nextWaiting.copy(status = TokenStatus.NOW_SERVING)

            tokensFlow.value = allTokens.map { token ->
                when (token.tokenId) {
                    completedToken?.tokenId -> completedToken
                    promotedToken.tokenId -> promotedToken
                    else -> token
                }
            }

            val currentSessions = sessionsFlow.value.toMutableMap()
            val session = currentSessions[service.id] ?: QueueSession(
                serviceId = service.id,
                currentServingToken = null,
                nextTokenNumber = 1
            )
            currentSessions[service.id] = session.copy(
                currentServingToken = promotedToken.tokenNumber
            )
            sessionsFlow.value = currentSessions

            CallNextResult.Advanced(
                completedToken = completedToken,
                nowServingToken = promotedToken
            )
        }
    }

    override suspend fun completeCurrentToken(service: QueueService): CompleteTokenResult {
        return mutex.withLock {
            val allTokens = tokensFlow.value
            val currentServing = allTokens.firstOrNull {
                it.serviceId == service.id && it.status == TokenStatus.NOW_SERVING
            } ?: return@withLock CompleteTokenResult.NoServingToken

            if (!currentServing.status.canTransitionTo(TokenStatus.COMPLETED)) {
                return@withLock CompleteTokenResult.NoServingToken
            }

            val completedToken = currentServing.copy(status = TokenStatus.COMPLETED)
            tokensFlow.value = allTokens.map { token ->
                if (token.tokenId == completedToken.tokenId) completedToken else token
            }

            val currentSessions = sessionsFlow.value.toMutableMap()
            val session = currentSessions[service.id] ?: QueueSession(
                serviceId = service.id,
                currentServingToken = null,
                nextTokenNumber = 1
            )
            currentSessions[service.id] = session.copy(currentServingToken = null)
            sessionsFlow.value = currentSessions

            CompleteTokenResult.Completed(completedToken)
        }
    }
}

/**
 * Provides a single shared repository instance across screens in Local Demo Mode.
 * Initialized with RoomQueueRepository at app startup; falls back to InMemoryQueueRepository
 * in standalone JVM unit tests.
 */
object QueueRepositoryProvider {
    @Volatile
    private var repository: QueueRepository? = null

    val instance: QueueRepository
        get() = repository ?: synchronized(this) {
            repository ?: InMemoryQueueRepository().also { repository = it }
        }

    fun initialize(context: Context) {
        if (repository is RoomQueueRepository) return
        synchronized(this) {
            if (repository !is RoomQueueRepository) {
                val database = QueueWiseDatabase.getInstance(context)
                repository = RoomQueueRepository(database)
            }
        }
    }
}
