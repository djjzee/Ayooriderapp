package com.jcdevstudio.ayooriderapp

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.jcdevstudio.ayooriderapp.model.RiderCustomer
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import com.jcdevstudio.ayooriderapp.model.RiderStore
import com.jcdevstudio.ayooriderapp.ui.RiderShoppingDialog
import com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode
import com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RiderShoppingFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun directionsAndDirectPayWorkInDarkModeWithLargeText() {
        val destinations = mutableListOf<Destination>()
        showShopping(AyooThemeMode.DARK, qrAllowed = true, fontScale = 1.5f, directions = { title, address, lat, lng ->
            destinations += Destination(title, address, lat, lng)
        })
        compose.onNodeWithContentDescription("Navigate to pickup").performClick()
        compose.onNodeWithContentDescription("Navigate to drop-off").performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    Destination("Navigate to pickup", "Store Street", 14.65, 120.98),
                    Destination("Navigate to drop-off", "Customer Street", 14.67, 120.99)
                ),
                destinations
            )
        }
        openStorePayment()
        compose.onNodeWithText("Cash").assertIsEnabled()
        compose.onNodeWithText("Scan to pay").assertIsEnabled()
        compose.onNodeWithText("Review & Pay").assertDoesNotExist()
        compose.onNodeWithText("Personal GCash").assertDoesNotExist()
        compose.onNodeWithText("Cash").performClick()
        compose.onNodeWithText("Record cash payment").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Cash").assertIsEnabled()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onNodeWithText("Shopping Checklist").isDisplayed() }
        compose.onNodeWithText("Pay").assertIsEnabled()
    }

    @Test fun unavailableQrCannotBeLaunchedFromPaymentInLightMode() {
        showShopping(AyooThemeMode.LIGHT, qrAllowed = false)
        openStorePayment()
        compose.onNodeWithText("Cash").assertIsEnabled()
        compose.onNodeWithText("Scan to pay").assertIsNotEnabled()
        compose.onNodeWithText("QR payment unavailable").assertIsDisplayed()
    }

    @Test fun unresolvedItemsKeepPayDisabledInSystemMode() {
        showShopping(AyooThemeMode.SYSTEM, qrAllowed = true, itemStatus = "pending")
        compose.onNodeWithText("Shopping checklist").performClick()
        compose.onNodeWithText("Resolve 1 item").assertIsNotEnabled()
    }

    private fun openStorePayment() {
        compose.onNodeWithText("Shopping checklist").performClick()
        compose.onNodeWithText("Pay").assertIsEnabled().performClick()
        compose.onNodeWithText("Store Payment").assertIsDisplayed()
        compose.onNodeWithText("Store total").assertIsDisplayed()
    }

    private fun showShopping(
        theme: AyooThemeMode,
        qrAllowed: Boolean,
        fontScale: Float = 1f,
        itemStatus: String = "found",
        directions: (String, String, Double?, Double?) -> Unit = { _, _, _, _ -> }
    ) {
        val shopping = JSONObject()
            .put("state", "shopping")
            .put("estimated_cents", 2000)
            .put("cash_advance_enabled", true)
            .put("store", JSONObject().put("name", "Sample store").put("address", "Store Street")
                .put("latitude", 14.65).put("longitude", 120.98))
            .put("customer", JSONObject().put("name", "Sample customer").put("delivery_address", "Customer Street"))
            .put("pricing", JSONObject().put("actual_cents", 2000))
            .put("store_payment_sources", JSONObject().put("company_qr_live", qrAllowed))
            .put(
                "items",
                JSONArray().put(JSONObject().put("order_item_id", 1).put("status", itemStatus)
                    .put("original_cents", 2000).put("actual_cents", 2000)
                    .put("original", JSONObject().put("item_name", "Lugaw").put("quantity", 1)))
            )
        val order = RiderOrder(
            id = 42, orderNo = "42", status = "rider_assigned", statusLabel = "Assigned",
            paymentMethod = "cod", paymentStatus = "unpaid", subtotal = 20.0, deliveryFee = 39.0, total = 59.0,
            deliveryAddress = "Customer Street", deliveryLatitude = 14.67, deliveryLongitude = 120.99,
            notes = null, createdAt = "", store = RiderStore(1, "Sample store", "Store Street", 14.0, 120.0),
            customer = RiderCustomer("Sample customer", null, null), items = emptyList()
        )
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AyooriderappTheme(theme) {
                    RiderShoppingDialog(
                        token = "test-token",
                        orderId = order.id,
                        order = order,
                        loadShopping = { shopping },
                        openDirections = directions,
                        onClose = { error("Back closed the shopping flow unexpectedly") }
                    )
                }
            }
        }
        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodes(hasText("Shopping checklist")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private data class Destination(val title: String, val address: String, val lat: Double?, val lng: Double?)
}
