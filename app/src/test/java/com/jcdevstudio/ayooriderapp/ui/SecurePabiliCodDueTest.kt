package com.jcdevstudio.ayooriderapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurePabiliCodDueTest {
    @Test fun noOnlinePaymentRequiresActualBalance() {
        assertEquals(64100L, securePabiliCodDueCents(64100L, 0L, null))
    }

    @Test fun verifiedFullGcashMeansNoCashCollection() {
        assertEquals(0L, securePabiliCodDueCents(64100L, 64100L, 0L))
    }

    @Test fun verifiedPartialGcashOnlyCollectsDifference() {
        assertEquals(14100L, securePabiliCodDueCents(64100L, 50000L, 14100L))
    }

    @Test fun verifiedOverpaymentDoesNotRequestCash() {
        assertEquals(0L, securePabiliCodDueCents(64100L, 70000L, 0L))
    }

    @Test fun serverAmountWinsOverStaleClientMath() {
        assertEquals(2000L, securePabiliCodDueCents(64100L, 64100L, 2000L))
    }

    @Test fun absentServerValueRecalculatesFromVerifiedAmounts() {
        assertEquals(14100L, securePabiliCodDueCents(64100L, 50000L, null))
    }

    @Test fun malformedNegativeDueNeverAsksForNegativeCash() {
        assertEquals(0L, securePabiliCodDueCents(64100L, 50000L, -1000L))
    }
}
