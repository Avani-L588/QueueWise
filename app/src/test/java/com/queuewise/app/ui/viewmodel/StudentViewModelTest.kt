package com.queuewise.app.ui.viewmodel

import com.queuewise.app.data.InMemoryQueueRepository
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class StudentViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial state starts empty for selected service`() = runTest {
        val repository = InMemoryQueueRepository()
        val viewModel = StudentViewModel(repository = repository, initialService = QueueService.CANTEEN)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(QueueService.CANTEEN, state.selectedService)
        assertEquals(emptyList<Any>(), state.serviceTokens)
        assertNull(state.trackedToken)
        assertNull(state.currentServingToken)
        assertEquals(0, state.waitingPosition)
        assertEquals(0, state.tokensAhead)
        assertEquals(0, state.totalWaitingCount)
        assertFalse(state.isGenerating)
        assertNull(state.feedbackMessage)

        collectJob.cancel()
    }

    @Test
    fun `generating sequential tokens updates tracked token, waiting position, and feedback`() = runTest {
        val repository = InMemoryQueueRepository()
        val viewModel = StudentViewModel(repository = repository, initialService = QueueService.CANTEEN)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.generateToken()
        advanceUntilIdle()

        val firstState = viewModel.uiState.value
        assertEquals(1, firstState.serviceTokens.size)
        assertEquals(1, firstState.trackedToken?.tokenNumber)
        assertEquals(TokenStatus.WAITING, firstState.trackedToken?.status)
        assertEquals(1, firstState.waitingPosition)
        assertEquals(0, firstState.tokensAhead)
        assertEquals("Generated token C-01 for Canteen.", firstState.feedbackMessage)

        viewModel.generateToken()
        advanceUntilIdle()

        val secondState = viewModel.uiState.value
        assertEquals(2, secondState.serviceTokens.size)
        assertEquals(2, secondState.trackedToken?.tokenNumber)
        assertEquals(2, secondState.waitingPosition)
        assertEquals(1, secondState.tokensAhead)
        assertEquals(2, secondState.totalWaitingCount)
        assertEquals("Generated token C-02 for Canteen.", secondState.feedbackMessage)

        // Switching back to track C-01 updates waiting position dynamically to #1
        val firstTokenId = secondState.serviceTokens.first().tokenId
        viewModel.trackToken(firstTokenId)
        advanceUntilIdle()

        val trackedFirstState = viewModel.uiState.value
        assertEquals(1, trackedFirstState.trackedToken?.tokenNumber)
        assertEquals(1, trackedFirstState.waitingPosition)
        assertEquals(0, trackedFirstState.tokensAhead)

        collectJob.cancel()
    }

    @Test
    fun `changing selected service keeps queues independent and clears stale feedback`() = runTest {
        val repository = InMemoryQueueRepository()
        val viewModel = StudentViewModel(repository = repository, initialService = QueueService.CANTEEN)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.generateToken()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.feedbackMessage)

        viewModel.selectService(QueueService.COLLEGE_OFFICE)
        advanceUntilIdle()

        val officeEmptyState = viewModel.uiState.value
        assertEquals(QueueService.COLLEGE_OFFICE, officeEmptyState.selectedService)
        assertEquals(emptyList<Any>(), officeEmptyState.serviceTokens)
        assertNull(officeEmptyState.trackedToken)
        assertNull(officeEmptyState.feedbackMessage)

        viewModel.generateToken()
        advanceUntilIdle()
        viewModel.generateToken()
        advanceUntilIdle()

        val officeTwoTokens = viewModel.uiState.value
        assertEquals(2, officeTwoTokens.serviceTokens.size)
        assertEquals("O-02", officeTwoTokens.trackedToken?.formattedCode(QueueService.COLLEGE_OFFICE))
        assertEquals(2, officeTwoTokens.waitingPosition)
        assertEquals("Generated token O-02 for College Office.", officeTwoTokens.feedbackMessage)

        // Returning to Canteen restores Canteen's independent token C-01
        viewModel.selectService(QueueService.CANTEEN)
        advanceUntilIdle()

        val canteenRestored = viewModel.uiState.value
        assertEquals(1, canteenRestored.serviceTokens.size)
        assertEquals("C-01", canteenRestored.trackedToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(1, canteenRestored.waitingPosition)

        collectJob.cancel()
    }

    @Test
    fun `rapid repeated generateToken calls while in flight only generate one token`() = runTest {
        val repository = InMemoryQueueRepository()
        val viewModel = StudentViewModel(repository = repository, initialService = QueueService.LABORATORY)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        // Simulate rapid double-tap before coroutine finishes on StandardTestDispatcher
        viewModel.generateToken()
        viewModel.generateToken()
        viewModel.generateToken()
        advanceUntilIdle()

        val afterRapidTap = viewModel.uiState.value
        assertEquals(1, afterRapidTap.serviceTokens.size)
        assertEquals("L-01", afterRapidTap.trackedToken?.formattedCode(QueueService.LABORATORY))
        assertFalse(afterRapidTap.isGenerating)

        // After completion, a subsequent tap generates L-02 sequentially
        viewModel.generateToken()
        advanceUntilIdle()

        val afterSecondClick = viewModel.uiState.value
        assertEquals(2, afterSecondClick.serviceTokens.size)
        assertEquals("L-02", afterSecondClick.trackedToken?.formattedCode(QueueService.LABORATORY))

        collectJob.cancel()
    }
}
