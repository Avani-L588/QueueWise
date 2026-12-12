package com.queuewise.app.model

/**
 * Valid lifecycle states for a student's queue token.
 * Transitions only move forward: WAITING -> NOW_SERVING -> COMPLETED.
 */
enum class TokenStatus(val label: String) {
    WAITING("WAITING"),
    NOW_SERVING("NOW SERVING"),
    COMPLETED("COMPLETED");

    fun canTransitionTo(next: TokenStatus): Boolean {
        return when (this) {
            WAITING -> next == NOW_SERVING
            NOW_SERVING -> next == COMPLETED
            COMPLETED -> false
        }
    }
}

/**
 * Represents a single token generated for a specific college service.
 */
data class QueueToken(
    val tokenId: Long,
    val serviceId: String,
    val tokenNumber: Int,
    val status: TokenStatus,
    val createdAt: Long
) {
    fun formattedCode(service: QueueService): String {
        return "${service.tokenPrefix}-${tokenNumber.toString().padStart(2, '0')}"
    }
}

/**
 * Tracks the active session counters for a single service queue.
 */
data class QueueSession(
    val serviceId: String,
    val currentServingToken: Int?,
    val nextTokenNumber: Int,
    val isActive: Boolean = true
)

/**
 * Pure queue calculation rules shared across student and staff workflows.
 * Keeping these calculations pure makes them easy to test and guarantees
 * waiting positions are never hardcoded or negative.
 */
object QueueCalculator {

    /**
     * Computes the student's 1-based waiting position in the queue for [token].
     * - Returns 0 when the token is NOW_SERVING or COMPLETED (never negative).
     * - Returns the 1-based order among WAITING tokens for the same service when WAITING.
     */
    fun calculateWaitingPosition(
        token: QueueToken?,
        serviceTokens: List<QueueToken>
    ): Int {
        if (token == null || token.status != TokenStatus.WAITING) {
            return 0
        }
        val position = serviceTokens.count {
            it.serviceId == token.serviceId &&
                it.status == TokenStatus.WAITING &&
                it.tokenNumber <= token.tokenNumber
        }
        return position.coerceAtLeast(1)
    }

    /**
     * Returns how many WAITING tokens are strictly ahead of [token].
     * Always >= 0.
     */
    fun calculateTokensAhead(
        token: QueueToken?,
        serviceTokens: List<QueueToken>
    ): Int {
        if (token == null || token.status != TokenStatus.WAITING) {
            return 0
        }
        return serviceTokens.count {
            it.serviceId == token.serviceId &&
                it.status == TokenStatus.WAITING &&
                it.tokenNumber < token.tokenNumber
        }.coerceAtLeast(0)
    }

    /**
     * Finds the token currently marked NOW_SERVING for [serviceId], if any.
     */
    fun findCurrentServingToken(
        serviceId: String,
        tokens: List<QueueToken>
    ): QueueToken? {
        return tokens.firstOrNull {
            it.serviceId == serviceId && it.status == TokenStatus.NOW_SERVING
        }
    }
}
