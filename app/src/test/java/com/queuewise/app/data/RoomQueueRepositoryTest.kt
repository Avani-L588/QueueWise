package com.queuewise.app.data

import com.queuewise.app.data.local.QueueDao
import com.queuewise.app.data.local.QueueSessionEntity
import com.queuewise.app.data.local.QueueTokenEntity
import com.queuewise.app.data.local.ServiceEntity
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Simulates persisted SQLite tables across repository instances to verify
 * RoomQueueRepository SQL/DAO contract, seeding idempotency, and restart continuity.
 */
private class PersistedFakeQueueDao : QueueDao {
    private var nextId = 1L
    val services = linkedMapOf<String, ServiceEntity>()
    val sessionsFlow = MutableStateFlow<Map<String, QueueSessionEntity>>(emptyMap())
    val tokensFlow = MutableStateFlow<List<QueueTokenEntity>>(emptyList())

    override fun observeTokensForService(serviceId: String): Flow<List<QueueTokenEntity>> {
        return tokensFlow.map { list ->
            list.filter { it.serviceId == serviceId }.sortedBy { it.tokenNumber }
        }
    }

    override fun observeSessionForService(serviceId: String): Flow<QueueSessionEntity?> {
        return sessionsFlow.map { it[serviceId] }
    }

    override suspend fun insertServices(services: List<ServiceEntity>) {
        services.forEach { entity ->
            this.services.putIfAbsent(entity.serviceId, entity)
        }
    }

    override suspend fun insertSessions(sessions: List<QueueSessionEntity>) {
        val updated = sessionsFlow.value.toMutableMap()
        sessions.forEach { entity ->
            if (!updated.containsKey(entity.serviceId)) {
                updated[entity.serviceId] = entity
            }
        }
        sessionsFlow.value = updated
    }

    override suspend fun getSessionForService(serviceId: String): QueueSessionEntity? {
        return sessionsFlow.value[serviceId]
    }

    override suspend fun updateSession(session: QueueSessionEntity) {
        sessionsFlow.value = sessionsFlow.value + (session.serviceId to session)
    }

    override suspend fun insertToken(token: QueueTokenEntity): Long {
        val id = nextId++
        tokensFlow.value = tokensFlow.value + token.copy(tokenId = id)
        return id
    }

    override suspend fun getNextWaitingToken(serviceId: String): QueueTokenEntity? {
        return tokensFlow.value
            .filter { it.serviceId == serviceId && it.status == TokenStatus.WAITING.name }
            .minByOrNull { it.tokenNumber }
    }

    override suspend fun getCurrentServingToken(serviceId: String): QueueTokenEntity? {
        return tokensFlow.value
            .filter { it.serviceId == serviceId && it.status == TokenStatus.NOW_SERVING.name }
            .minByOrNull { it.tokenNumber }
    }

    override suspend fun updateTokenStatus(tokenId: Long, status: String) {
        tokensFlow.value = tokensFlow.value.map { token ->
            if (token.tokenId == tokenId) token.copy(status = status) else token
        }
    }
}

class RoomQueueRepositoryTest {

    @Test
    fun `persists sequential tokens and serving state across simulated repository restart`() = runBlocking {
        val persistedDao = PersistedFakeQueueDao()
        val firstLaunchRepo = RoomQueueRepository(persistedDao) { it() }

        val c1 = firstLaunchRepo.generateToken(QueueService.CANTEEN)
        val c2 = firstLaunchRepo.generateToken(QueueService.CANTEEN)
        val o1 = firstLaunchRepo.generateToken(QueueService.COLLEGE_OFFICE)
        firstLaunchRepo.callNext(QueueService.CANTEEN)

        assertEquals(1, c1.tokenNumber)
        assertEquals(2, c2.tokenNumber)
        assertEquals(1, o1.tokenNumber)

        // Simulate creating a fresh repository instance after app restart reading same DB tables
        val restartedRepo = RoomQueueRepository(persistedDao) { it() }

        val canteenAfterRestart = restartedRepo.observeTokensForService(QueueService.CANTEEN.id).first()
        val canteenSessionAfterRestart = restartedRepo.observeSessionForService(QueueService.CANTEEN.id).first()
        val officeAfterRestart = restartedRepo.observeTokensForService(QueueService.COLLEGE_OFFICE.id).first()

        assertEquals(listOf(TokenStatus.NOW_SERVING, TokenStatus.WAITING), canteenAfterRestart.map { it.status })
        assertEquals(1, canteenSessionAfterRestart.currentServingToken)
        assertEquals(3, canteenSessionAfterRestart.nextTokenNumber)
        assertEquals(listOf(TokenStatus.WAITING), officeAfterRestart.map { it.status })

        // Generating another Canteen token after restart must continue sequentially at #3
        val c3 = restartedRepo.generateToken(QueueService.CANTEEN)
        assertEquals(3, c3.tokenNumber)
        assertEquals(TokenStatus.WAITING, c3.status)
    }

    @Test
    fun `callNext and completeCurrentToken handle empty queues and service isolation`() = runBlocking {
        val dao = PersistedFakeQueueDao()
        val repository = RoomQueueRepository(dao) { it() }

        assertEquals(CallNextResult.QueueEmpty, repository.callNext(QueueService.LABORATORY))
        assertEquals(CompleteTokenResult.NoServingToken, repository.completeCurrentToken(QueueService.LABORATORY))

        val l1 = repository.generateToken(QueueService.LABORATORY)
        val advanced = repository.callNext(QueueService.LABORATORY) as CallNextResult.Advanced
        assertNull(advanced.completedToken)
        assertEquals(l1.tokenId, advanced.nowServingToken.tokenId)
        assertEquals(TokenStatus.NOW_SERVING, advanced.nowServingToken.status)

        val completed = repository.completeCurrentToken(QueueService.LABORATORY) as CompleteTokenResult.Completed
        assertEquals(l1.tokenId, completed.token.tokenId)
        assertEquals(TokenStatus.COMPLETED, completed.token.status)

        val labSession = repository.observeSessionForService(QueueService.LABORATORY.id).first()
        assertNull(labSession.currentServingToken)
        assertEquals(2, labSession.nextTokenNumber)
        assertEquals(3, dao.services.size)
    }
}
