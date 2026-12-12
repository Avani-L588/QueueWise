package com.queuewise.app.data

import com.queuewise.app.data.local.QueueDao
import com.queuewise.app.data.local.QueueSessionEntity
import com.queuewise.app.data.local.QueueTokenEntity
import com.queuewise.app.data.local.ServiceEntity
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Simulates persisted SQLite tables across repository instances in JVM unit tests.
 */
class PersistedFakeQueueDao : QueueDao {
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
