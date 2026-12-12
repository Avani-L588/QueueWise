package com.queuewise.app.data

import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
}
