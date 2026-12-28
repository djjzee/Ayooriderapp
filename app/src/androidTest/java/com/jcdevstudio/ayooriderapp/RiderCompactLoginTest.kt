package com.jcdevstudio.ayooriderapp

import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import com.jcdevstudio.ayooriderapp.ui.RiderLogin
import com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme
import com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode
import org.junit.Rule
import org.junit.Test
import java.io.File

class RiderCompactLoginTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private fun captureRegistration(name: String) {
        compose.waitForIdle()
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val bitmap = compose.runOnIdle {
            compose.activity.findViewById<android.view.View>(android.R.id.content).drawToBitmap()
        }
        File(instrumentation.targetContext.getExternalFilesDir(null),name+".png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    @Test fun registrationLightTheme() {
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.LIGHT) { com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}) } }
        compose.onNodeWithText("Get started").assertIsDisplayed()
        captureRegistration("registration-light")
    }
    @Test fun registrationNextStaysVisible() {
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.DARK) { com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}) } }
        captureRegistration("registration-dark")
        compose.onNodeWithText("Get started").assertIsDisplayed().performClick()
        compose.onNodeWithText("Next").assertIsDisplayed()
    }
    @Test fun registrationVehicleOptionsAndTerms() {
        val identity = com.jcdevstudio.ayooriderapp.core.network.RiderGoogleRegistrationRequired(
            "", "registration-ui@example.invalid", "Test", "Applicant"
        )
        compose.setContent {
            AyooriderappTheme(themeMode = AyooThemeMode.SYSTEM) {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.size(320.dp, 550.dp)
                ) {
                    com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}, googleRegistration = identity)
                }
            }
        }
        fun next() = compose.onNodeWithText("Next").assertIsDisplayed().assertIsEnabled().performClick()
        compose.onNodeWithText("Get started").performClick()
        next()
        compose.onNodeWithText("Next").assertIsNotEnabled()
        compose.onNode(isToggleable()).assertIsOff().performScrollTo().performClick()
        next()
        val deliveries = listOf("Food", "Mart", "Pharmacy", "Pabili", "Express", "Marketplace")
        val all = deliveries + "Ride"
        val cargo = listOf("Express", "Marketplace")
        val car = listOf("Express", "Ride")
        val expected = listOf(
            "Motorcycle" to all, "Sedan" to car, "SUV" to car, "Minivan" to cargo,
            "L300 / Cargo Van" to cargo, "FB-type Long Van" to cargo, "Pickup" to listOf("Express"),
            "Bicycle" to deliveries
        )
        expected.forEachIndexed { index, (vehicle, services) ->
            compose.onNodeWithText(vehicle).performScrollTo().performClick()
            compose.onNodeWithText(vehicle).assertIsSelected()
            if (index == 0) captureRegistration("partner-options")
            compose.onNodeWithText("View booking options").assertIsDisplayed().performClick()
            if (index == 0) captureRegistration("partner-motorcycle")
            for (name in all) {
                val node = compose.onNodeWithText(name)
                if (name in services) node.assertExists() else node.assertDoesNotExist()
            }
            if (index < expected.lastIndex) compose.onNodeWithContentDescription("Back").performClick()
        }
        next()
        compose.onNodeWithText("Under an AYOO Operator").performClick()
        next()
        compose.onNodeWithText("Enter your operator referral code.").assertIsDisplayed()
        compose.onNodeWithText("Direct AYOO Partner").performClick()
        next()
        compose.onNodeWithText("Personal details").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Direct AYOO Partner").assertIsSelected()
    }
    @Test fun registrationReviewWithBicycleDraft() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val identity = com.jcdevstudio.ayooriderapp.core.network.RiderGoogleRegistrationRequired(
            "", "bicycle-ui@example.invalid", "Test", "Applicant"
        )
        val draft = com.jcdevstudio.ayooriderapp.ui.RegistrationDraft(context, identity.email)
        try {
            draft.write("vehicleType", "Bicycle")
            draft.write("phone", "9123456789")
            draft.write("address", "Test address")
            draft.write("latitude", 8.0)
            draft.write("longitude", 124.0)
            draft.write("password", "test-only")
            draft.write("confirmPassword", "test-only")
            val keys = listOf("profile", "license_front", "license_back", "license_selfie", "motor_front", "motor_back", "motor_side")
            draft.write("documents", keys.associate { it + "_image" to byteArrayOf(1) })
            compose.waitUntil(10000) { draft.read("documents", emptyMap<String, ByteArray>()).size == keys.size }
            compose.setContent {
                AyooriderappTheme(themeMode = AyooThemeMode.DARK) {
                    com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}, googleRegistration = identity)
                }
            }
            fun press(label: String = "Next") = compose.onNodeWithText(label).assertIsDisplayed().performClick()
            press("Get started")
            press()
            compose.onNode(isToggleable()).assertIsOff().performScrollTo().performClick()
            press()
            press("View booking options")
            press()
            press()
            compose.onNodeWithText("Personal details").assertIsDisplayed()
            press()
            compose.onNodeWithText("Verified by Google").assertExists()
            press()
            compose.onNodeWithText("Plate number").assertDoesNotExist()
            press()
            compose.onNodeWithText("Official Receipt (OR)").assertDoesNotExist()
            press()
            compose.onNodeWithText("Government-issued ID").assertIsDisplayed()
            press()
            compose.onNodeWithText("Bicycle photos").assertIsDisplayed()
            press("Review application")
            compose.onNodeWithText("Submit application").assertIsDisplayed()
            compose.onNodeWithText("test-only", substring = true).assertDoesNotExist()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Bicycle photos").assertIsDisplayed()
        } finally {
            draft.clear()
        }
    }
    @Test fun keyboardDoesNotMoveLoginFields() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.DARK) { RiderLogin(RiderSessionManager(context)) {} } }
        val fields = compose.onAllNodes(hasSetTextAction())
        val emailBounds = fields[0].fetchSemanticsNode().boundsInRoot
        val passwordBounds = fields[1].fetchSemanticsNode().boundsInRoot
        fields[0].performClick()
        fields[0].performTextInput("rider@example.com")
        Thread.sleep(1000)
        compose.waitForIdle()
        org.junit.Assert.assertEquals(emailBounds, fields[0].fetchSemanticsNode().boundsInRoot)
        org.junit.Assert.assertEquals(passwordBounds, fields[1].fetchSemanticsNode().boundsInRoot)
        fields[1].performClick()
        fields[1].performTextInput("example-password")
        Thread.sleep(700)
        compose.waitForIdle()
        org.junit.Assert.assertEquals(passwordBounds, fields[1].fetchSemanticsNode().boundsInRoot)
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
    }
    @Test fun compactLoginFitsWithValidationError() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.DARK) { RiderLogin(RiderSessionManager(context)) {} } }
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
        compose.onNodeWithText("Email or phone").assertIsDisplayed()
        compose.onNodeWithText("Password").assertIsDisplayed()
        compose.onNodeWithText("Log In").assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
        compose.onNodeWithText("Register as Rider / Driver").assertIsDisplayed()
        val size=context.resources.configuration.screenHeightDp
        fun capture(suffix:String){val image=instrumentation.uiAutomation.takeScreenshot();File(context.getExternalFilesDir(null),"rider-login-"+size+"-"+suffix+".png").outputStream().use {image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
        capture("normal")
        compose.onNodeWithText("Log In").performClick()
        compose.onNodeWithText("Enter your rider email/phone and password.").assertIsDisplayed()
        compose.onNodeWithText("Register as Rider / Driver").assertIsDisplayed()
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
        capture("validation")
    }
}
