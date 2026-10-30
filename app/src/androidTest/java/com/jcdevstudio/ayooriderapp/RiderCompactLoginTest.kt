package com.jcdevstudio.ayooriderapp

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import com.jcdevstudio.ayooriderapp.ui.RiderLogin
import com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme
import com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode
import org.junit.Rule
import org.junit.Test
import java.io.File

class RiderCompactLoginTest {
    @get:Rule val compose = createComposeRule()
    private fun captureRegistration(name: String) {
        compose.waitForIdle()
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val bitmap=instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.getExternalFilesDir(null),name+".png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    @Test fun registrationLightTheme() {
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.LIGHT) { com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}) } }
        compose.onNodeWithText("Next →").assertIsDisplayed()
        captureRegistration("registration-light")
    }
    @Test fun registrationNextStaysVisible() {
        compose.setContent { AyooriderappTheme(themeMode=AyooThemeMode.DARK) { com.jcdevstudio.ayooriderapp.ui.RiderRegister(onBack = {}) } }
        captureRegistration("registration-dark")
        compose.onNodeWithText("Next →").assertIsDisplayed().performClick()
        compose.onNodeWithText("Next →").assertIsDisplayed()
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
        compose.onNodeWithText("Register as Rider Partner").assertIsDisplayed()
        val size=context.resources.configuration.screenHeightDp
        fun capture(suffix:String){val image=instrumentation.uiAutomation.takeScreenshot();File(context.getExternalFilesDir(null),"rider-login-"+size+"-"+suffix+".png").outputStream().use {image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
        capture("normal")
        compose.onNodeWithText("Log In").performClick()
        compose.onNodeWithText("Enter your rider email/phone and password.").assertIsDisplayed()
        compose.onNodeWithText("Register as Rider Partner").assertIsDisplayed()
        compose.onAllNodes(hasScrollAction()).assertCountEquals(0)
        capture("validation")
    }
}
