package com.queuewise.app.data

import androidx.room.withTransaction
import com.queuewise.app.data.local.QueueDao
import com.queuewise.app.data.local.QueueSessionEntity
import com.queuewise.app.data.local.QueueTokenEntity
import com.queuewise.app.data.local.QueueWiseDatabase
import com.queuewise.app.data.local.ServiceEntity
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.QueueSession
import com.queuewise.app.model.QueueToken
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Room-backed implementation of [QueueRepository] that persists services,
 * queue sessions, and tokens in SQLite across application restarts.
 */
class RoomQueueRepository(
    private val dao: QueueDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit
) : QueueRepository {

    constructor(database: QueueWiseDatabase) : this(
        dao = database.queueDao(),
        runInTransaction = { block -> database.withTransaction { block() } }
    )

    private val writeMutex = Mutex()
    private var seeded = false

    private suspend fun ensureSeeded() {
        if (seeded) return
        val services = QueueService.entries.map { service ->
            ServiceEntity(
                serviceId = service.id,
                serviceName = service.displayName,
                isActive = true
            )
        }
        val sessions = QueueService.entries.map { service ->
            QueueSessionEntity(
                sessionId = "session_${service.id}",
                serviceId = service.id,
                currentServingToken = null,
                nextTokenNumber = 1,
                sessionStatus = "ACTIVE"
            )
        }
        dao.insertServices(services)
        dao.insertSessions(sessions)
        seeded = true
    }

    override fun observeTokensForService(serviceId: String): Flow<List<QueueToken>> {
        return dao.observeTokensForService(serviceId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeSessionForService(serviceId: String): Flow<QueueSession> {
        return dao.observeSessionForService(serviceId).map { entity ->
            entity?.toDomain() ?: QueueSession(
                serviceId = serviceId,
                currentServingToken = null,
                nextTokenNumber = 1
            )
        }
    }

    override suspend fun generateToken(service: QueueService): QueueToken {
        return writeMutex.withLock {
            var createdToken: QueueToken? = null
            runInTransaction {
                ensureSeeded()
                val session = dao.getSessionForService(service.id) ?: QueueSessionEntity(
                    sessionId = "session_${service.id}",
                    serviceId = service.id,
                    currentServingToken = null,
                    nextTokenNumber = 1
                ).also { dao.insertSessions(listOf(it)) }

                val assignedNumber = session.nextTokenNumber
                val now = System.currentTimeMillis()
                val entity = QueueTokenEntity(
                    serviceId = service.id,
                    tokenNumber = assignedNumber,
                    status = TokenStatus.WAITING.name,
                    createdAt = now
                )
                val insertedId = dao.insertToken(entity)
                dao.updateSession(session.copy(nextTokenNumber = assignedNumber + 1))

                createdToken = entity.copy(tokenId = insertedId).toDomain()
            }
            checkNotNull(createdToken) { "Token creation transaction did not produce a token." }
        }
    }

    override suspend fun callNext(service: QueueService): CallNextResult {
        return writeMutex.withLock {
            var result: CallNextResult = CallNextResult.QueueEmpty
            runInTransaction {
                ensureSeeded()
                val nextWaitingEntity = dao.getNextWaitingToken(service.id)
                if (nextWaitingEntity == null) {
                    result = CallNextResult.QueueEmpty
                    return@runInTransaction
                }

                val currentServingEntity = dao.getCurrentServingToken(service.id)
                val nextWaiting = nextWaitingEntity.toDomain()
                val currentServing = currentServingEntity?.toDomain()

                if (!nextWaiting.status.canTransitionTo(TokenStatus.NOW_SERVING)) {
                    result = CallNextResult.QueueEmpty
                    return@runInTransaction
                }
                if (currentServing != null && !currentServing.status.canTransitionTo(TokenStatus.COMPLETED)) {
                    result = CallNextResult.QueueEmpty
                    return@runInTransaction
                }

                val completedToken = if (currentServing != null) {
                    dao.updateTokenStatus(currentServing.tokenId, TokenStatus.COMPLETED.name)
                    currentServing.copy(status = TokenStatus.COMPLETED)
                } else {
                    null
                }

                dao.updateTokenStatus(nextWaiting.tokenId, TokenStatus.NOW_SERVING.name)
                val promotedToken = nextWaiting.copy(status = TokenStatus.NOW_SERVING)

                val session = dao.getSessionForService(service.id)
                if (session != null) {
                    dao.updateSession(session.copy(currentServingToken = promotedToken.tokenNumber))
                }

                result = CallNextResult.Advanced(
                    completedToken = completedToken,
                    nowServingToken = promotedToken
                )
            }
            result
        }
    }

    override suspend fun completeCurrentToken(service: QueueService): CompleteTokenResult {
        return writeMutex.withLock {
            var result: CompleteTokenResult = CompleteTokenResult.NoServingToken
            runInTransaction {
                ensureSeeded()
                val currentServingEntity = dao.getCurrentServingToken(service.id)
                if (currentServingEntity == null) {
                    result = CompleteTokenResult.NoServingToken
                    return@runInTransaction
                }

                val currentServing = currentServingEntity.toDomain()
                if (!currentServing.status.canTransitionTo(TokenStatus.COMPLETED)) {
                    result = CompleteTokenResult.NoServingToken
                    return@runInTransaction
                }

                dao.updateTokenStatus(currentServing.tokenId, TokenStatus.COMPLETED.name)
                val session = dao.getSessionForService(service.id)
                if (session != null) {
                    dao.updateSession(session.copy(currentServingToken = null))
                }

                result = CompleteTokenResult.Completed(
                    currentServing.copy(status = TokenStatus.COMPLETED)
                )
            }
            result
        }
    }
}
