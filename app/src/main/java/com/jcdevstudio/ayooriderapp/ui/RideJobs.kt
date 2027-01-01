package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.notification.AyooBookingSound
import com.jcdevstudio.ayooriderapp.core.notification.ExpressOffers
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import kotlinx.coroutines.*
import org.json.JSONObject
import java.util.Locale

private val bookingLabels = linkedMapOf(
    "food" to "Food", "mart" to "Mart", "pharmacy" to "Pharmacy", "pabili" to "Pabili",
    "express" to "Express", "ride" to "Ride", "marketplace" to "Marketplace"
)

internal class VehicleBoard(
    private val token: String,
    private val scope: CoroutineScope,
    private val market: MarketplaceBoard
) {
    var data by mutableStateOf<JSONObject?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var version = 0
    private val services get() = data?.optJSONObject("services")
    val active get() = data?.optJSONObject("active")
    val offers get() = data?.optJSONArray("offers")
    var alertId by mutableStateOf<Long?>(null)
    val availability get() = data?.optString("availability_message")?.takeUnless { it.isBlank() || it == "null" }
    val emptyMessage get() = error ?: availability ?: data?.optDouble("pickup_radius_km")
        ?.takeIf { it.isFinite() }?.let { "No matching Ride requests within $it km." }
        ?: "No nearby passenger requests."
    val paused get() = data?.optBoolean("approved") == true && bookingLabels.keys.none(::enabled)
    val hasDispatch get() = listOf("food","mart","pharmacy","pabili").any(::allows)
    // The authenticated jobs endpoint also enforces opt-in if settings are temporarily unavailable.
    val checkExpressJobs get() = enabled("express") || (data == null && error != null)
    fun allows(key: String) = services?.has(key) == true
    fun enabled(key: String) = services?.optBoolean(key) == true

    suspend fun refresh() {
        if (token.isBlank() || busy) return
        val revision = ++version
        try {
            val result = RiderApiClient.ride(token, "board")
            if (revision == version) { data = result; error = null }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            if (revision == version) {
                error = "Could not refresh vehicle services."
                alertId = null
            }
        }
    }

    fun send(action: String, body: JSONObject, done: () -> Unit = {}) {
        if (busy || token.isBlank()) return
        busy = true
        version++
        scope.launch {
            try {
                data = RiderApiClient.ride(token, action, body)
                error = null
                done()
                launch { market.refresh() }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Please refresh your booking settings." }
            finally { busy = false }
        }
    }
}

@Composable
internal fun rememberVehicleBoard(session: RiderSessionManager, market: MarketplaceBoard, jobsVisible: Boolean): VehicleBoard {
    val token = session.token
    val scope = rememberCoroutineScope()
    val board = remember(token) { VehicleBoard(token.orEmpty(), scope, market) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    LaunchedEffect(board, lifecycle, jobsVisible, board.enabled("ride")) {
        if (token.isNullOrBlank()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                board.refresh()
                if (session.token != token) return@repeatOnLifecycle
                if (board.data?.optBoolean("needs_init") == true) board.send("initialize", JSONObject())
                val offers = board.offers
                val ids = List(offers?.length() ?: 0) { offers?.optJSONObject(it)?.optLong("id") ?: 0L }
                if (board.alertId !in ids) board.alertId = null
                if (board.error == null && board.active == null && board.enabled("ride") && ids.isNotEmpty()) {
                    ExpressOffers.rideHistory.takeNew(session.rider()?.riderId ?: 0L, ids)?.let {
                        board.alertId = it
                        runCatching { AyooBookingSound.play(context) }
                    }
                }
                delay(when {
                    board.error != null || board.active != null || board.enabled("ride") -> 5_000L
                    jobsVisible -> 12_000L
                    else -> 60_000L
                })
            }
        }
    }
    return board
}

@Composable
internal fun VehicleBookingRows(board: VehicleBoard, manage: () -> Unit) {
    val data = board.data
    val scope = rememberCoroutineScope()
    if (data == null && board.error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (data != null) {
        TextButton(onClick = manage, modifier = Modifier.fillMaxWidth()) {
            Text(if (data.optBoolean("approved")) "Active vehicle · " + partnerVehicleLabel(data.optString("vehicle"))
                else "Choose an approved vehicle")
        }
        bookingLabels.forEach { (key, title) ->
            if (board.allows(key)) {
                val locked = key == "ride" && !data.optBoolean("cleared")
                val note = when {
                    locked -> "Ride access restricted. Contact AYOO support."
                    key == "ride" && !data.optBoolean("open") -> "Passenger bookings are paused"
                    key == "ride" -> "Passenger trips"
                    key == "express" -> "Parcels and documents"
                    key == "marketplace" -> "Seller pickups"
                    key == "pabili" -> "Shop and deliver"
                    key == "food" -> "Prepared meals"
                    key == "mart" -> "Groceries and retail"
                    else -> "Medicine pickup"
                }
                HorizontalDivider()
                RiderBookingSwitchRow(title, note, board.enabled(key), enabled = !board.busy && !locked) {
                    board.send("preference", JSONObject().put("vehicle_id", data.getLong("vehicle_id"))
                        .put("service", key).put("enabled", it))
                }
            }
        }
        if (board.paused) Text("Bookings paused", Modifier.padding(16.dp))
    }
    board.error?.let {
        Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { scope.launch { board.refresh() } }) { Text("Refresh") }
    }
}

@Composable
internal fun RideShortcut(board: VehicleBoard, open: () -> Unit) {
    OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(if (board.active != null) "Ride · Current trip" else "Ride · ${board.offers?.length() ?: 0} available")
    }
}

private fun rideMoney(n: Long) = String.format(Locale.US, "₱%,.2f", n / 100.0)

@Composable
internal fun RideBookingAlert(board: VehicleBoard, open: () -> Unit) {
    val id = board.alertId ?: return
    val offers = board.offers ?: return
    val trip = (0 until offers.length()).mapNotNull { offers.optJSONObject(it) }.firstOrNull { it.optLong("id") == id } ?: return
    AlertDialog(
        onDismissRequest = { board.alertId = null },
        title = { Text("New Ride booking") },
        text = { RideSummary(trip) },
        confirmButton = { Button(onClick = open) { Text("View rides") } },
        dismissButton = { TextButton(onClick = { board.alertId = null }) { Text("Later") } }
    )
}

@Composable
internal fun RideSummary(trip: JSONObject) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Ride #${trip.optLong("id")} · ${trip.optInt("passengers")} passenger(s)", style = MaterialTheme.typography.titleMedium)
        Text("Pickup · " + trip.optString("pickup"), maxLines = 2)
        Text("Destination · " + trip.optString("destination"), maxLines = 2)
        Text("Earnings " + rideMoney(trip.optLong("earning_cents")), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun RideJobs(board: VehicleBoard, accepted: () -> Unit, navigate: (Double, Double, String) -> Unit) {
    val scope = rememberCoroutineScope()
    val active = board.active
    val offers = board.offers
    LaunchedEffect(board) { board.refresh() }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedButton(onClick = { scope.launch { board.refresh() } }, enabled = !board.busy) { Text("Refresh rides") }
            board.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (active == null && (offers?.length() ?: 0) == 0 && board.error == null) item { Text(board.emptyMessage) }
        items(if (active != null) 1 else offers?.length() ?: 0) { index ->
            val trip = active ?: offers!!.getJSONObject(index)
            val id = trip.getLong("id")
            val status = trip.optString("status")
            var pin by remember(id) { mutableStateOf("") }
            val action = when (status) {
                "accepted" -> "arrive"
                "arrived" -> "start"
                "in_trip" -> "complete"
                else -> "accept"
            }
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ride #$id · ${trip.optInt("passengers")} passenger(s)", style = MaterialTheme.typography.titleMedium)
                    if (active != null) Text(trip.optString("passenger"))
                    Text("Pickup · " + trip.getString("pickup"))
                    Text("Destination · " + trip.getString("destination"))
                    Text("${trip.getInt("meters") / 1000.0} km · Earnings " + rideMoney(trip.getLong("earning_cents")))
                    if (active != null) {
                        val drop = status == "in_trip"
                        val prefix = if (drop) "dest" else "pickup"
                        TextButton(onClick = { navigate(trip.getDouble(prefix + "_lat"), trip.getDouble(prefix + "_lng"),
                            trip.getString(if (drop) "destination" else "pickup")) }) { Text("Navigate") }
                        if (drop) Text("Collect cash · " + rideMoney(trip.getLong("fare_cents")))
                    }
                    if (action == "start") OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text("Passenger PIN") })
                    Button(enabled = !board.busy && (action != "start" || pin.length == 4), onClick = {
                        board.send(action, JSONObject().put("id", id).put("pin", pin)) {
                            if (action == "accept") accepted()
                            pin = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(when (action) {
                            "accept" -> "Accept ride"
                            "arrive" -> "Arrived at pickup"
                            "start" -> "Start trip"
                            else -> "Cash received · Complete trip"
                        })
                    }
                }
            }
        }
    }
}
