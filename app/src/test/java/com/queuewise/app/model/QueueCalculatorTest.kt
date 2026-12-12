package com.queuewise.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueCalculatorTest {

    private fun token(
        id: Long,
        serviceId: String = QueueService.CANTEEN.id,
        number: Int,
        status: TokenStatus
    ) = QueueToken(
        tokenId = id,
        serviceId = serviceId,
        tokenNumber = number,
        status = status,
        createdAt = 1_000L + id
    )

    @Test
    fun `waiting position is dynamic and ignores other services`() {
        val tokens = listOf(
            token(id = 1, serviceId = QueueService.CANTEEN.id, number = 1, status = TokenStatus.NOW_SERVING),
            token(id = 2, serviceId = QueueService.CANTEEN.id, number = 2, status = TokenStatus.WAITING),
            token(id = 3, serviceId = QueueService.LABORATORY.id, number = 1, status = TokenStatus.WAITING),
            token(id = 4, serviceId = QueueService.CANTEEN.id, number = 3, status = TokenStatus.WAITING)
        )

        val canteenSecond = tokens[1]
        val canteenThird = tokens[3]

        assertEquals(1, QueueCalculator.calculateWaitingPosition(canteenSecond, tokens))
        assertEquals(0, QueueCalculator.calculateTokensAhead(canteenSecond, tokens))
        assertEquals(2, QueueCalculator.calculateWaitingPosition(canteenThird, tokens))
        assertEquals(1, QueueCalculator.calculateTokensAhead(canteenThird, tokens))
    }

    @Test
    fun `waiting position is never negative for serving, completed, or null tokens`() {
        val serving = token(id = 1, number = 1, status = TokenStatus.NOW_SERVING)
        val completed = token(id = 2, number = 2, status = TokenStatus.COMPLETED)

        assertEquals(0, QueueCalculator.calculateWaitingPosition(serving, listOf(serving)))
        assertEquals(0, QueueCalculator.calculateWaitingPosition(completed, listOf(completed)))
        assertEquals(0, QueueCalculator.calculateWaitingPosition(null, emptyList()))
        assertEquals(0, QueueCalculator.calculateTokensAhead(serving, listOf(serving)))
    }

    @Test
    fun `findCurrentServingToken returns only matching service serving token`() {
        val labServing = token(id = 1, serviceId = QueueService.LABORATORY.id, number = 4, status = TokenStatus.NOW_SERVING)
        val canteenWaiting = token(id = 2, serviceId = QueueService.CANTEEN.id, number = 1, status = TokenStatus.WAITING)

        assertNull(QueueCalculator.findCurrentServingToken(QueueService.CANTEEN.id, listOf(labServing, canteenWaiting)))
        assertEquals(
            labServing,
            QueueCalculator.findCurrentServingToken(QueueService.LABORATORY.id, listOf(labServing, canteenWaiting))
        )
    }

    @Test
    fun `token status transitions only allow forward progression`() {
        assertTrue(TokenStatus.WAITING.canTransitionTo(TokenStatus.NOW_SERVING))
        assertFalse(TokenStatus.WAITING.canTransitionTo(TokenStatus.COMPLETED))
        assertTrue(TokenStatus.NOW_SERVING.canTransitionTo(TokenStatus.COMPLETED))
        assertFalse(TokenStatus.NOW_SERVING.canTransitionTo(TokenStatus.WAITING))
        assertFalse(TokenStatus.COMPLETED.canTransitionTo(TokenStatus.WAITING))
        assertFalse(TokenStatus.COMPLETED.canTransitionTo(TokenStatus.NOW_SERVING))
    }

    @Test
    fun `college office waiting positions update dynamically when earlier token is serving or completed`() {
        val o1Serving = token(id = 1, serviceId = QueueService.COLLEGE_OFFICE.id, number = 1, status = TokenStatus.NOW_SERVING)
        val o2Waiting = token(id = 2, serviceId = QueueService.COLLEGE_OFFICE.id, number = 2, status = TokenStatus.WAITING)
        val o3Waiting = token(id = 3, serviceId = QueueService.COLLEGE_OFFICE.id, number = 3, status = TokenStatus.WAITING)
        val canteenWaiting = token(id = 4, serviceId = QueueService.CANTEEN.id, number = 1, status = TokenStatus.WAITING)

        val allTokens = listOf(o1Serving, o2Waiting, o3Waiting, canteenWaiting)

        assertEquals(0, QueueCalculator.calculateWaitingPosition(o1Serving, allTokens))
        assertEquals(1, QueueCalculator.calculateWaitingPosition(o2Waiting, allTokens))
        assertEquals(0, QueueCalculator.calculateTokensAhead(o2Waiting, allTokens))
        assertEquals(2, QueueCalculator.calculateWaitingPosition(o3Waiting, allTokens))
        assertEquals(1, QueueCalculator.calculateTokensAhead(o3Waiting, allTokens))
        assertEquals(o1Serving, QueueCalculator.findCurrentServingToken(QueueService.COLLEGE_OFFICE.id, allTokens))
    }
}
