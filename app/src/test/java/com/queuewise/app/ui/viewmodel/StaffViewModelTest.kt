package com.queuewise.app.ui.viewmodel

import com.queuewise.app.data.InMemoryQueueRepository
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `empty queue disables Call Next and Complete Current safely`() = runTest {
        val repository = InMemoryQueueRepository()
        val staffViewModel = StaffViewModel(repository = repository, initialService = QueueService.CANTEEN)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            staffViewModel.uiState.collect {}
        }
        advanceUntilIdle()

        val initial = staffViewModel.uiState.value
        assertFalse(initial.canCallNext)
        assertFalse(initial.canCompleteCurrent)
        assertNull(initial.currentServingToken)
        assertNull(initial.nextWaitingToken)
        assertEquals(emptyList<Any>(), initial.waitingTokens)

        // Calling callNext on an empty queue must remain safe
        staffViewModel.callNext()
        advanceUntilIdle()

        val afterCall = staffViewModel.uiState.value
        assertNull(afterCall.currentServingToken)
        assertEquals("No waiting tokens in Canteen queue.", afterCall.feedbackMessage)

        collectJob.cancel()
    }

    @Test
    fun `staff callNext and completeCurrent update queue and sync with student view`() = runTest {
        val repository = InMemoryQueueRepository()
        val studentViewModel = StudentViewModel(repository = repository, initialService = QueueService.CANTEEN)
        val staffViewModel = StaffViewModel(repository = repository, initialService = QueueService.CANTEEN)

        val studentJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            studentViewModel.uiState.collect {}
        }
        val staffJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            staffViewModel.uiState.collect {}
        }

        // Student generates C-01 and C-02
        studentViewModel.generateToken()
        advanceUntilIdle()
        studentViewModel.generateToken()
        advanceUntilIdle()

        assertEquals(2, staffViewModel.uiState.value.waitingTokens.size)
        assertEquals("C-01", staffViewModel.uiState.value.nextWaitingToken?.formattedCode(QueueService.CANTEEN))
        assertTrue(staffViewModel.uiState.value.canCallNext)
        assertFalse(staffViewModel.uiState.value.canCompleteCurrent)

        // Staff calls C-01
        staffViewModel.callNext()
        advanceUntilIdle()

        val staffAfterFirst = staffViewModel.uiState.value
        assertEquals("C-01", staffAfterFirst.currentServingToken?.formattedCode(QueueService.CANTEEN))
        assertEquals("C-02", staffAfterFirst.nextWaitingToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(1, staffAfterFirst.waitingTokens.size)
        assertEquals("Now serving C-01.", staffAfterFirst.feedbackMessage)
        assertTrue(staffAfterFirst.canCompleteCurrent)

        // Student screen tracking C-02 immediately sees C-01 serving and position updated to #1
        val studentAfterFirst = studentViewModel.uiState.value
        assertEquals("C-01", studentAfterFirst.currentServingToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(1, studentAfterFirst.waitingPosition)
        assertEquals(0, studentAfterFirst.tokensAhead)
        assertEquals(TokenStatus.WAITING, studentAfterFirst.trackedToken?.status)

        // Staff calls C-02 -> C-01 becomes COMPLETED, C-02 becomes NOW_SERVING
        staffViewModel.callNext()
        advanceUntilIdle()

        val staffAfterSecond = staffViewModel.uiState.value
        assertEquals("C-02", staffAfterSecond.currentServingToken?.formattedCode(QueueService.CANTEEN))
        assertNull(staffAfterSecond.nextWaitingToken)
        assertEquals(1, staffAfterSecond.completedCount)
        assertFalse(staffAfterSecond.canCallNext)
        assertTrue(staffAfterSecond.canCompleteCurrent)
        assertEquals("Completed C-01. Now serving C-02.", staffAfterSecond.feedbackMessage)

        val studentAfterSecond = studentViewModel.uiState.value
        assertEquals(TokenStatus.NOW_SERVING, studentAfterSecond.trackedToken?.status)
        assertEquals(0, studentAfterSecond.waitingPosition)

        // Staff completes C-02
        staffViewModel.completeCurrentToken()
        advanceUntilIdle()

        val staffDone = staffViewModel.uiState.value
        assertNull(staffDone.currentServingToken)
        assertEquals(2, staffDone.completedCount)
        assertFalse(staffDone.canCompleteCurrent)
        assertEquals(TokenStatus.COMPLETED, studentViewModel.uiState.value.trackedToken?.status)

        studentJob.cancel()
        staffJob.cancel()
    }

    @Test
    fun `rapid repeated callNext taps while in flight only advance once`() = runTest {
        val repository = InMemoryQueueRepository()
        repository.generateToken(QueueService.COLLEGE_OFFICE)
        repository.generateToken(QueueService.COLLEGE_OFFICE)

        val staffViewModel = StaffViewModel(repository = repository, initialService = QueueService.COLLEGE_OFFICE)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            staffViewModel.uiState.collect {}
        }
        advanceUntilIdle()

        staffViewModel.callNext()
        staffViewModel.callNext()
        staffViewModel.callNext()
        advanceUntilIdle()

        val state = staffViewModel.uiState.value
        assertEquals("O-01", state.currentServingToken?.formattedCode(QueueService.COLLEGE_OFFICE))
        assertEquals(1, state.waitingTokens.size)
        assertEquals("O-02", state.nextWaitingToken?.formattedCode(QueueService.COLLEGE_OFFICE))
        assertFalse(state.isProcessing)

        collectJob.cancel()
    }

    @Test
    fun `switching staff service isolates each queue`() = runTest {
        val repository = InMemoryQueueRepository()
        repository.generateToken(QueueService.CANTEEN)
        repository.generateToken(QueueService.LABORATORY)

        val staffViewModel = StaffViewModel(repository = repository, initialService = QueueService.CANTEEN)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            staffViewModel.uiState.collect {}
        }
        advanceUntilIdle()

        staffViewModel.callNext()
        advanceUntilIdle()
        assertEquals("C-01", staffViewModel.uiState.value.currentServingToken?.formattedCode(QueueService.CANTEEN))

        staffViewModel.selectService(QueueService.LABORATORY)
        advanceUntilIdle()

        val labState = staffViewModel.uiState.value
        assertEquals(QueueService.LABORATORY, labState.selectedService)
        assertNull(labState.currentServingToken)
        assertEquals("L-01", labState.nextWaitingToken?.formattedCode(QueueService.LABORATORY))
        assertNull(labState.feedbackMessage)

        collectJob.cancel()
    }
}
