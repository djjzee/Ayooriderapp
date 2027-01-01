package com.jcdevstudio.ayooriderapp.core.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpressOfferHistoryTest {
    private val history = ExpressOfferHistory()

    @Test fun identicalBookingNumbersOnRideAndExpressAlertSeparately() {
        val jobs = listOf(96L)
        assertEquals(96L, ExpressOffers.history.takeNew(9L, jobs))
        assertEquals(96L, ExpressOffers.rideHistory.takeNew(9L, jobs))
        assertNull(ExpressOffers.rideHistory.takeNew(9L, jobs))
        assertNull(ExpressOffers.history.takeNew(9L, jobs))
    }

    @Test fun sameOfferDoesNotRingAgainAfterAnEmptyRefreshOrReorder() {
        assertEquals(21L, history.takeNew(7L, listOf(21L, 23L)))
        assertNull(history.takeNew(7L, emptyList()))
        assertNull(history.takeNew(7L, listOf(23L, 21L)))
        assertEquals(26L, history.takeNew(7L, listOf(21L, 26L)))
    }

    @Test fun anotherRiderCanReceiveTheSameOffer() {
        assertNull(history.takeNew(0L, listOf(5L)))
        assertNull(history.takeNew(8L, listOf(0L, -1L)))
        assertEquals(5L, history.takeNew(8L, listOf(5L)))
        assertEquals(5L, history.takeNew(9L, listOf(5L)))
    }

    @Test fun historyCompactionKeepsAllCurrentIds() {
        val jobs = (1L..502L).toList()
        assertEquals(1L, history.takeNew(42L, jobs))
        assertNull(history.takeNew(42L, jobs.reversed()))
    }
}
