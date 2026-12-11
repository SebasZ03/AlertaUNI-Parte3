package com.erns.alertauni.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationEventStoreTest {
    @Test
    fun duplicateEventIsIgnored() {
        assertNull(updatedNotificationEventIds("41\n42", "42", 100))
    }

    @Test
    fun newEventIsAppendedAndHistoryRemainsBounded() {
        assertEquals(
            listOf("2", "3", "4"),
            updatedNotificationEventIds("1\n2\n3", "4", 3)
        )
    }

    @Test
    fun existingHistoryDuplicatesAreCollapsed() {
        assertEquals(
            listOf("7", "8"),
            updatedNotificationEventIds("7\n7", "8", 10)
        )
    }
}
