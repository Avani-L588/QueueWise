package com.queuewise.app.data

import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
