package com.jcdevstudio.ayooriderapp.ui

import org.junit.Assert.*
import org.junit.Test

class RiderDeliveryNoteTest {
    @Test fun hidesGeneratedPaymentNote() { assertNull(riderDeliveryNote("Browser PayMongo checkout ABC-123. Payment confirmed before vendor notification.")) }
    @Test fun hidesMultiStorePaymentNote() { assertNull(riderDeliveryNote("Browser multi-store PayMongo checkout ABC-123. Payment confirmed before vendor notification.")) }
    @Test fun retainsDeliveryInstructions() { assertEquals("Please call at the gate.",riderDeliveryNote("Browser PayMongo checkout ABC-123. Payment confirmed before vendor notification. Please call at the gate.")) }
    @Test fun ordinaryCustomerNoteIsUnchanged() { assertEquals("Blue gate, second floor.",riderDeliveryNote("Blue gate, second floor.")) }
}
