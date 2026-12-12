package com.queuewise.app.data

import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryQueueRepositoryTest {

    @Test
    fun `generates sequential tokens independently per service`() = runBlocking {
        val repository = InMemoryQueueRepository()

        val c1 = repository.generateToken(QueueService.CANTEEN)
        val c2 = repository.generateToken(QueueService.CANTEEN)
        val l1 = repository.generateToken(QueueService.LABORATORY)

        assertEquals(1, c1.tokenNumber)
        assertEquals(2, c2.tokenNumber)
        assertEquals(1, l1.tokenNumber)
        assertEquals(TokenStatus.WAITING, c1.status)
        assertEquals(TokenStatus.WAITING, l1.status)

        val canteenTokens = repository.observeTokensForService(QueueService.CANTEEN.id).first()
        val labTokens = repository.observeTokensForService(QueueService.LABORATORY.id).first()
        val officeTokens = repository.observeTokensForService(QueueService.COLLEGE_OFFICE.id).first()

        assertEquals(listOf(1, 2), canteenTokens.map { it.tokenNumber })
        assertEquals(listOf(1), labTokens.map { it.tokenNumber })
        assertEquals(emptyList<Int>(), officeTokens.map { it.tokenNumber })
    }

    @Test
    fun `generates sequential tokens for College Office without affecting other services`() = runBlocking {
        val repository = InMemoryQueueRepository()

        val c1 = repository.generateToken(QueueService.CANTEEN)
        val o1 = repository.generateToken(QueueService.COLLEGE_OFFICE)
        val o2 = repository.generateToken(QueueService.COLLEGE_OFFICE)
        val o3 = repository.generateToken(QueueService.COLLEGE_OFFICE)

        assertEquals(1, c1.tokenNumber)
        assertEquals(1, o1.tokenNumber)
        assertEquals(2, o2.tokenNumber)
        assertEquals(3, o3.tokenNumber)
        assertEquals("O-01", o1.formattedCode(QueueService.COLLEGE_OFFICE))
        assertEquals("O-02", o2.formattedCode(QueueService.COLLEGE_OFFICE))
        assertEquals("O-03", o3.formattedCode(QueueService.COLLEGE_OFFICE))

        val officeTokens = repository.observeTokensForService(QueueService.COLLEGE_OFFICE.id).first()
        val canteenTokens = repository.observeTokensForService(QueueService.CANTEEN.id).first()
        val labTokens = repository.observeTokensForService(QueueService.LABORATORY.id).first()

        assertEquals(listOf(1, 2, 3), officeTokens.map { it.tokenNumber })
        assertTrue(officeTokens.all { it.status == TokenStatus.WAITING })
        assertEquals(listOf(1), canteenTokens.map { it.tokenNumber })
        assertEquals(emptyList<Int>(), labTokens.map { it.tokenNumber })
    }

    @Test
    fun `callNext advances only selected service without skipping tokens and guards empty queue`() = runBlocking {
        val repository = InMemoryQueueRepository()

        assertEquals(CallNextResult.QueueEmpty, repository.callNext(QueueService.CANTEEN))
        assertEquals(CompleteTokenResult.NoServingToken, repository.completeCurrentToken(QueueService.CANTEEN))

        val c1 = repository.generateToken(QueueService.CANTEEN)
        val c2 = repository.generateToken(QueueService.CANTEEN)
        val l1 = repository.generateToken(QueueService.LABORATORY)

        val firstAdvance = repository.callNext(QueueService.CANTEEN) as CallNextResult.Advanced
        assertEquals(null, firstAdvance.completedToken)
        assertEquals(c1.tokenId, firstAdvance.nowServingToken.tokenId)
        assertEquals(TokenStatus.NOW_SERVING, firstAdvance.nowServingToken.status)

        // Laboratory must remain untouched while Canteen advances
        val labAfterCanteenCall = repository.observeTokensForService(QueueService.LABORATORY.id).first()
        assertEquals(listOf(TokenStatus.WAITING), labAfterCanteenCall.map { it.status })
        assertEquals(l1.tokenId, labAfterCanteenCall.first().tokenId)

        val secondAdvance = repository.callNext(QueueService.CANTEEN) as CallNextResult.Advanced
        assertEquals(c1.tokenId, secondAdvance.completedToken?.tokenId)
        assertEquals(TokenStatus.COMPLETED, secondAdvance.completedToken?.status)
        assertEquals(c2.tokenId, secondAdvance.nowServingToken.tokenId)
        assertEquals(TokenStatus.NOW_SERVING, secondAdvance.nowServingToken.status)

        // Waiting queue is now empty so callNext must not advance again
        assertEquals(CallNextResult.QueueEmpty, repository.callNext(QueueService.CANTEEN))

        // Completing current token moves c2 -> COMPLETED and clears currentServingToken
        val completed = repository.completeCurrentToken(QueueService.CANTEEN) as CompleteTokenResult.Completed
        assertEquals(c2.tokenId, completed.token.tokenId)
        assertEquals(TokenStatus.COMPLETED, completed.token.status)

        val canteenSession = repository.observeSessionForService(QueueService.CANTEEN.id).first()
        assertEquals(null, canteenSession.currentServingToken)
    }
}
