package com.queuewise.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.queuewise.app.data.local.QueueWiseDatabase
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.TokenStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented SQLite persistence test verifying real Room database close & reopen behavior.
 */
@RunWith(AndroidJUnit4::class)
class RoomQueuePersistenceTest {

    private val dbName = "queuewise_test.db"
    private lateinit var database: QueueWiseDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(dbName)
        database = Room.databaseBuilder(context, QueueWiseDatabase::class.java, dbName).build()
    }

    @After
    fun tearDown() {
        database.close()
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(dbName)
    }

    @Test
    fun tokensAndCurrentServingPersistAcrossDatabaseReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo1 = RoomQueueRepository(database)

        repo1.generateToken(QueueService.CANTEEN)
        repo1.generateToken(QueueService.CANTEEN)
        repo1.callNext(QueueService.CANTEEN)
        database.close()

        database = Room.databaseBuilder(context, QueueWiseDatabase::class.java, dbName).build()
        val repo2 = RoomQueueRepository(database)

        val tokens = repo2.observeTokensForService(QueueService.CANTEEN.id).first()
        val session = repo2.observeSessionForService(QueueService.CANTEEN.id).first()
        val c3 = repo2.generateToken(QueueService.CANTEEN)

        assertEquals(listOf(1, 2), tokens.map { it.tokenNumber })
        assertEquals(listOf(TokenStatus.NOW_SERVING, TokenStatus.WAITING), tokens.map { it.status })
        assertEquals(1, session.currentServingToken)
        assertEquals(3, c3.tokenNumber)
    }

    @Test
    fun allThreeServicesPersistIndependentlyAcrossDatabaseReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo1 = RoomQueueRepository(database)

        repo1.generateToken(QueueService.CANTEEN)
        repo1.generateToken(QueueService.CANTEEN)
        repo1.generateToken(QueueService.LABORATORY)
        repo1.generateToken(QueueService.COLLEGE_OFFICE)
        repo1.generateToken(QueueService.COLLEGE_OFFICE)
        repo1.generateToken(QueueService.COLLEGE_OFFICE)

        // Advance Canteen once and College Office twice; leave Laboratory waiting
        repo1.callNext(QueueService.CANTEEN)
        repo1.callNext(QueueService.COLLEGE_OFFICE)
        repo1.callNext(QueueService.COLLEGE_OFFICE)
        database.close()

        database = Room.databaseBuilder(context, QueueWiseDatabase::class.java, dbName).build()
        val repo2 = RoomQueueRepository(database)

        val canteen = repo2.observeTokensForService(QueueService.CANTEEN.id).first()
        val lab = repo2.observeTokensForService(QueueService.LABORATORY.id).first()
        val office = repo2.observeTokensForService(QueueService.COLLEGE_OFFICE.id).first()

        assertEquals(listOf(TokenStatus.NOW_SERVING, TokenStatus.WAITING), canteen.map { it.status })
        assertEquals(listOf(TokenStatus.WAITING), lab.map { it.status })
        assertEquals(
            listOf(TokenStatus.COMPLETED, TokenStatus.NOW_SERVING, TokenStatus.WAITING),
            office.map { it.status }
        )
    }
}
