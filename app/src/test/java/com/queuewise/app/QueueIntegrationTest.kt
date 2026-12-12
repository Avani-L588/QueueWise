package com.queuewise.app

import com.queuewise.app.data.PersistedFakeQueueDao
import com.queuewise.app.data.RoomQueueRepository
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import com.queuewise.app.ui.viewmodel.HomeViewModel
import com.queuewise.app.ui.viewmodel.MainDispatcherRule
import com.queuewise.app.ui.viewmodel.StaffViewModel
import com.queuewise.app.ui.viewmodel.StudentViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * End-to-end integration tests verifying HomeViewModel, StudentViewModel, StaffViewModel,
 * and RoomQueueRepository working together across all three services and simulated restarts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QueueIntegrationTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `full student staff home flow updates live summaries and preserves service isolation across restart`() = runTest {
        val persistedDao = PersistedFakeQueueDao()
        val repo1 = RoomQueueRepository(persistedDao) { it() }

        val homeVm = HomeViewModel(repo1)
        val studentVm = StudentViewModel(repo1, QueueService.CANTEEN)
        val staffVm = StaffViewModel(repo1, QueueService.CANTEEN)

        val homeJob = launch(UnconfinedTestDispatcher(testScheduler)) { homeVm.summaries.collect {} }
        val studentJob = launch(UnconfinedTestDispatcher(testScheduler)) { studentVm.uiState.collect {} }
        val staffJob = launch(UnconfinedTestDispatcher(testScheduler)) { staffVm.uiState.collect {} }
        advanceUntilIdle()

        // 1. All queues start empty
        assertEquals("Queue empty", homeVm.summaries.value[QueueService.CANTEEN]?.statusLine())
        assertEquals("Queue empty", homeVm.summaries.value[QueueService.LABORATORY]?.statusLine())
        assertEquals("Queue empty", homeVm.summaries.value[QueueService.COLLEGE_OFFICE]?.statusLine())

        // 2. Generate C-01, C-02 in Canteen and L-01 in Laboratory
        studentVm.generateToken()
        advanceUntilIdle()
        studentVm.generateToken()
        advanceUntilIdle()

        studentVm.selectService(QueueService.LABORATORY)
        advanceUntilIdle()
        studentVm.generateToken()
        advanceUntilIdle()

        assertEquals("2 waiting • Not started yet", homeVm.summaries.value[QueueService.CANTEEN]?.statusLine())
        assertEquals("1 waiting • Not started yet", homeVm.summaries.value[QueueService.LABORATORY]?.statusLine())
        assertEquals("Queue empty", homeVm.summaries.value[QueueService.COLLEGE_OFFICE]?.statusLine())

        // 3. Staff calls next on Canteen -> C-01 NOW_SERVING, C-02 WAITING (#1)
        staffVm.callNext()
        advanceUntilIdle()

        assertEquals("Serving C-01 • 1 waiting", homeVm.summaries.value[QueueService.CANTEEN]?.statusLine())
        assertEquals("1 waiting • Not started yet", homeVm.summaries.value[QueueService.LABORATORY]?.statusLine())

        // Switch Student back to Canteen and verify live sync for C-02
        studentVm.selectService(QueueService.CANTEEN)
        advanceUntilIdle()
        assertEquals("C-02", studentVm.uiState.value.trackedToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(1, studentVm.uiState.value.waitingPosition)
        assertEquals("C-01", studentVm.uiState.value.currentServingToken?.formattedCode(QueueService.CANTEEN))

        // 4. Invalid operation guards on empty College Office
        staffVm.selectService(QueueService.COLLEGE_OFFICE)
        advanceUntilIdle()
        assertFalse(staffVm.uiState.value.canCallNext)
        assertFalse(staffVm.uiState.value.canCompleteCurrent)
        staffVm.callNext()
        advanceUntilIdle()
        assertNull(staffVm.uiState.value.currentServingToken)
        staffVm.completeCurrentToken()
        advanceUntilIdle()
        assertEquals("No token is currently being served for College Office.", staffVm.uiState.value.feedbackMessage)

        homeJob.cancel()
        studentJob.cancel()
        staffJob.cancel()

        // 5. Simulate app restart with new repository & ViewModels over same persisted DAO
        val repo2 = RoomQueueRepository(persistedDao) { it() }
        val restartedHome = HomeViewModel(repo2)
        val restartedStudent = StudentViewModel(repo2, QueueService.CANTEEN)
        val restartedStaff = StaffViewModel(repo2, QueueService.CANTEEN)

        val rHomeJob = launch(UnconfinedTestDispatcher(testScheduler)) { restartedHome.summaries.collect {} }
        val rStudentJob = launch(UnconfinedTestDispatcher(testScheduler)) { restartedStudent.uiState.collect {} }
        val rStaffJob = launch(UnconfinedTestDispatcher(testScheduler)) { restartedStaff.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("Serving C-01 • 1 waiting", restartedHome.summaries.value[QueueService.CANTEEN]?.statusLine())
        assertEquals("C-01", restartedStaff.uiState.value.currentServingToken?.formattedCode(QueueService.CANTEEN))
        assertEquals("C-02", restartedStaff.uiState.value.nextWaitingToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(TokenStatus.WAITING, restartedStudent.uiState.value.trackedToken?.status)
        assertEquals(1, restartedStudent.uiState.value.waitingPosition)

        // Next token generated after restart continues at C-03
        restartedStudent.generateToken()
        advanceUntilIdle()
        assertEquals("C-03", restartedStudent.uiState.value.trackedToken?.formattedCode(QueueService.CANTEEN))
        assertEquals(2, restartedStudent.uiState.value.waitingPosition)

        rHomeJob.cancel()
        rStudentJob.cancel()
        rStaffJob.cancel()
    }
}
