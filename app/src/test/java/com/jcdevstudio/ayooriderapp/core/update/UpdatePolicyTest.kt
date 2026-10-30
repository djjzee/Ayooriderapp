package com.jcdevstudio.ayooriderapp.core.update

import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    @Test fun ordinaryReleaseDoesNotRequireUpdate() { for (p in 0..3) assertFalse(UpdatePolicy.critical(p)) }
    @Test fun criticalReleaseRequiresUpdate() { for (p in 4..5) assertTrue(UpdatePolicy.critical(p)) }
    @Test fun firstPromptIsAllowed() { assertTrue(UpdatePolicy.mayPrompt(1000, 0)) }
    @Test fun cancellationIsNotPromptedAgainImmediately() { assertFalse(UpdatePolicy.mayPrompt(1001, 1000)) }
    @Test fun declinedReleaseWaitsFullDay() { assertFalse(UpdatePolicy.mayPrompt(1000 + UpdatePolicy.PROMPT_DELAY_MS - 1, 1000)) }
    @Test fun releaseCanBePromptedAfterFullDay() { assertTrue(UpdatePolicy.mayPrompt(1000 + UpdatePolicy.PROMPT_DELAY_MS, 1000)) }
    @Test fun clockCorrectionDoesNotSuppressForever() { assertTrue(UpdatePolicy.mayPrompt(900, 1000)) }
    @Test fun restartNeedsAllSafetyChecks() {
        for (screen in listOf(false,true)) for (resumed in listOf(false,true)) for (work in listOf(false,true))
            assertEquals(screen && resumed && work, UpdatePolicy.mayInterrupt(screen,resumed,work))
    }
    @Test fun onlineRiderCannotBeInterruptedEvenWithoutBooking() { assertFalse(UpdatePolicy.riderSafe("online",0)) }
    @Test fun offlineRiderWithGoodsCannotBeInterrupted() { assertFalse(UpdatePolicy.riderSafe("offline",1)) }
    @Test fun sharedDeliveryCannotBeInterrupted() { assertFalse(UpdatePolicy.riderSafe("offline",2)) }
    @Test fun offlineAndEmptyIsSafe() { assertTrue(UpdatePolicy.riderSafe("offline",0)) }
    @Test fun unknownPresenceFailsSafe() { assertFalse(UpdatePolicy.riderSafe("unknown",0)) }

    @Test fun ordinaryDeclineExpiresEvenWithoutProcessRestart() {
        assertTrue(UpdatePolicy.mayAutoPrompt(1000+UpdatePolicy.PROMPT_DELAY_MS,1000,false,false,true))
    }
    @Test fun ordinaryDeclineStillWaitsBeforeAnotherPrompt() {
        assertFalse(UpdatePolicy.mayAutoPrompt(1001,1000,false,false,true))
    }
    @Test fun criticalCancelShowsRequiredUiInsteadOfConsentLoop() {
        assertFalse(UpdatePolicy.mayAutoPrompt(1001,1000,true,true,true))
    }
    @Test fun interruptedImmediateUpdateCanResumeDespiteReminderDelay() {
        assertTrue(UpdatePolicy.mayAutoPrompt(1001,1000,true,true,false))
    }
    @Test fun newOrdinaryReleaseIsNotSuppressedByPreviousDecline() {
        assertTrue(UpdatePolicy.mayAutoPrompt(1001,0,false,false,true))
    }
}
