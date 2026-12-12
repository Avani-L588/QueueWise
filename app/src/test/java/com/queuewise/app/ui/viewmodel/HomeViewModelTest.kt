package com.queuewise.app.ui.viewmodel

import com.queuewise.app.data.InMemoryQueueRepository
import com.queuewise.app.model.QueueService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `home summaries reflect empty, waiting, serving, and completed transitions`() = runTest {
        val repository = InMemoryQueueRepository()
        val homeViewModel = HomeViewModel(repository)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeViewModel.summaries.collect {}
        }
        advanceUntilIdle()

        assertEquals("Queue empty", homeViewModel.summaries.value[QueueService.CANTEEN]?.statusLine())

        repository.generateToken(QueueService.CANTEEN)
        repository.generateToken(QueueService.CANTEEN)
        advanceUntilIdle()
        assertEquals(
            "2 waiting • Not started yet",
            homeViewModel.summaries.value[QueueService.CANTEEN]?.statusLine()
        )

        repository.callNext(QueueService.CANTEEN)
        advanceUntilIdle()
        assertEquals(
            "Serving C-01 • 1 waiting",
            homeViewModel.summaries.value[QueueService.CANTEEN]?.statusLine()
        )

        repository.callNext(QueueService.CANTEEN)
        advanceUntilIdle()
        assertEquals(
            "Serving C-02 • 0 waiting",
            homeViewModel.summaries.value[QueueService.CANTEEN]?.statusLine()
        )

        repository.completeCurrentToken(QueueService.CANTEEN)
        advanceUntilIdle()
        assertEquals("Queue empty", homeViewModel.summaries.value[QueueService.CANTEEN]?.statusLine())

        collectJob.cancel()
    }
}
