package com.queuewise.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.queuewise.app.model.QueueSession
import com.queuewise.app.model.QueueToken
import com.queuewise.app.model.TokenStatus

/**
 * Room table storing the three college services (Canteen, Laboratory, College Office).
 */
@Entity(tableName = "services")
data class ServiceEntity(
    @PrimaryKey val serviceId: String,
    val serviceName: String,
    val isActive: Boolean = true
)

/**
 * Room table storing each service's independent queue counters and current serving token.
 */
@Entity(
    tableName = "queue_sessions",
    indices = [Index(value = ["serviceId"], unique = true)]
)
data class QueueSessionEntity(
    @PrimaryKey val sessionId: String,
    val serviceId: String,
    val currentServingToken: Int?,
    val nextTokenNumber: Int,
    val sessionStatus: String = "ACTIVE"
) {
    fun toDomain(): QueueSession {
        return QueueSession(
            serviceId = serviceId,
            currentServingToken = currentServingToken,
            nextTokenNumber = nextTokenNumber,
            isActive = sessionStatus == "ACTIVE"
        )
    }
}

/**
 * Room table storing every generated token across restarts.
 */
@Entity(
    tableName = "queue_tokens",
    indices = [Index(value = ["serviceId", "tokenNumber"])]
)
data class QueueTokenEntity(
    @PrimaryKey(autoGenerate = true) val tokenId: Long = 0L,
    val serviceId: String,
    val tokenNumber: Int,
    val status: String,
    val createdAt: Long
) {
    fun toDomain(): QueueToken {
        val parsedStatus = TokenStatus.entries.firstOrNull { it.name == status }
            ?: TokenStatus.WAITING
        return QueueToken(
            tokenId = tokenId,
            serviceId = serviceId,
            tokenNumber = tokenNumber,
            status = parsedStatus,
            createdAt = createdAt
        )
    }
}
