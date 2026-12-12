package com.queuewise.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) defining SQL queries for services, sessions, and tokens.
 */
@Dao
interface QueueDao {

    @Query("SELECT * FROM queue_tokens WHERE serviceId = :serviceId ORDER BY tokenNumber ASC")
    fun observeTokensForService(serviceId: String): Flow<List<QueueTokenEntity>>

    @Query("SELECT * FROM queue_sessions WHERE serviceId = :serviceId LIMIT 1")
    fun observeSessionForService(serviceId: String): Flow<QueueSessionEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertServices(services: List<ServiceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessions(sessions: List<QueueSessionEntity>)

    @Query("SELECT * FROM queue_sessions WHERE serviceId = :serviceId LIMIT 1")
    suspend fun getSessionForService(serviceId: String): QueueSessionEntity?

    @Update
    suspend fun updateSession(session: QueueSessionEntity)

    @Insert
    suspend fun insertToken(token: QueueTokenEntity): Long

    @Query(
        "SELECT * FROM queue_tokens " +
            "WHERE serviceId = :serviceId AND status = 'WAITING' " +
            "ORDER BY tokenNumber ASC LIMIT 1"
    )
    suspend fun getNextWaitingToken(serviceId: String): QueueTokenEntity?

    @Query(
        "SELECT * FROM queue_tokens " +
            "WHERE serviceId = :serviceId AND status = 'NOW_SERVING' " +
            "ORDER BY tokenNumber ASC LIMIT 1"
    )
    suspend fun getCurrentServingToken(serviceId: String): QueueTokenEntity?

    @Query("UPDATE queue_tokens SET status = :status WHERE tokenId = :tokenId")
    suspend fun updateTokenStatus(tokenId: Long, status: String)
}
