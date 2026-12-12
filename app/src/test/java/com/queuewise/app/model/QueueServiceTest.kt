package com.queuewise.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueServiceTest {
    @Test
    fun `contains exactly three approved college services`() {
        assertEquals(3, QueueService.entries.size)
        assertEquals(
            listOf("Canteen", "Laboratory", "College Office"),
            QueueService.entries.map { it.displayName }
        )
    }

    @Test
    fun `fromId returns matching service and falls back to Canteen`() {
        assertEquals(QueueService.LABORATORY, QueueService.fromId("laboratory"))
        assertEquals(QueueService.COLLEGE_OFFICE, QueueService.fromId("college_office"))
        assertEquals(QueueService.CANTEEN, QueueService.fromId("unknown"))
        assertEquals(QueueService.CANTEEN, QueueService.fromId(null))
    }
}
