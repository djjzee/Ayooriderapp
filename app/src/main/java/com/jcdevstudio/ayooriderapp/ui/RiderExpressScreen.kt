package com.jcdevstudio.ayooriderapp.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun JSONArray?.expressObjects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun riderExpressMoney(cents: Int): String = "₱" + String.format(Locale.US,"%,.2f",cents / 100.0)

@Composable
private fun ExpressJobEarnings(row: JSONObject, commissionDue: Int, showPayment: Boolean = true) {
    val fare = row.optInt("fee_cents")
    val tip = row.optInt("tip_cents")
    val commission = row.optInt("commission_cents")
    val net = row.optInt("rider_earnings_cents", fare + tip)
    val rate = String.format(Locale.US, "%.2f", row.optInt("commission_bps") / 100.0).trimEnd('0').trimEnd('.')
    Text("Your earnings · ${riderExpressMoney(net)}", style = MaterialTheme.typography.titleLarge)
    Text("Delivery fare ${riderExpressMoney(fare)} · Tip ${riderExpressMoney(tip)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("AYOO commission ($rate%) · ${riderExpressMoney(commission)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (row.optString("payment_method", "cash") == "cash" && showPayment) {
        Text("Collect ${riderExpressMoney(fare + tip)} for delivery", style = MaterialTheme.typography.bodyMedium)
    } else if (row.optString("payment_method", "cash") != "cash") {
        if (showPayment) Text("Prepaid delivery", style = MaterialTheme.typography.bodyMedium)
        val offset = minOf(commissionDue, (fare - commission).coerceAtLeast(0))
        if (offset > 0) Text("Estimated commission balance deduction · ${riderExpressMoney(offset)}", style = MaterialTheme.typography.bodyMedium)
    }
}

private fun expressServiceLabel(code: String): String = when (code) {
    "verify_driver" -> "Show driver profile at pickup"
    "thermal_bag" -> "Insulated box required"
    "fragile" -> "Fragile parcel"
    "loading_help" -> "Extra helper"
    else -> ""
}

private fun riderExpressSchedule(row: JSONObject): String? {
    if (row.isNull("scheduled_at")) return null
    val utc = SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val local = SimpleDateFormat("MMM d · h:mm a",Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Manila") }
    return utc.parse(row.getString("scheduled_at"))?.let(local::format)
}

internal fun partnerVehicleLabel(code: String): String = when (code.lowercase(Locale.ROOT)) {
    "bicycle" -> "Bicycle"
    "motorcycle" -> "Motorcycle"
    "sedan" -> "Sedan"
    "crossover" -> "Crossover SUV"
    "minivan" -> "SUV / Minivan"
    "pickup" -> "Pickup"
    "cargo_van" -> "L300 / Cargo Van"
    "long_van" -> "FB-type Long Van"
    else -> code.replace('_', ' ').ifBlank { "Vehicle" }
}

private fun JSONObject.vehicleText(key: String): String =
    if (isNull(key)) "" else optString(key).trim()

@Composable
private fun RiderMyVehicles(token: String, onRefreshProfile: () -> Unit) {
    var data by remember(token) { mutableStateOf<JSONObject?>(null) }
    var loading by remember(token) { mutableStateOf(true) }
    var failed by remember(token) { mutableStateOf(false) }
    var refresh by remember(token) { mutableIntStateOf(0) }
    var adding by remember(token) { mutableStateOf(false) }

    LaunchedEffect(token, refresh) {
        loading = true
        failed = false
        try {
            data = RiderApiClient.partnerVehicles(token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            data = null
            failed = true
        } finally {
            loading = false
        }
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("My Vehicles", style = MaterialTheme.typography.titleLarge)
            Text("Your registered vehicles under one AYOO account.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            val current = data?.optJSONObject("current_vehicle")
            if (current != null) {
                Text("Current registered vehicle", style = MaterialTheme.typography.labelLarge)
                Text(partnerVehicleLabel(current.vehicleText("vehicle_code")),
                    style = MaterialTheme.typography.titleMedium)
                current.vehicleText("plate").takeIf { it.isNotBlank() }?.let {
                    Text("Plate: $it", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Loading your vehicles…", style = MaterialTheme.typography.bodyMedium)
            } else if (failed) {
                Text("Vehicle inventory is temporarily unavailable.",
                    color = MaterialTheme.colorScheme.error)
            } else if (data != null) {
                val rows = data?.optJSONArray("vehicles").expressObjects()
                if (rows.isEmpty()) {
                    Text("No vehicle records are available yet. Your existing registration is unchanged.")
                } else {
                    rows.forEach { vehicle ->
                        HorizontalDivider()
                        Text(partnerVehicleLabel(vehicle.vehicleText("vehicle_code")),
                            style = MaterialTheme.typography.titleMedium)
                        val description = listOf(vehicle.vehicleText("brand"), vehicle.vehicleText("model"),
                            vehicle.vehicleText("model_year")).filter { it.isNotBlank() }.joinToString(" ")
                        if (description.isNotBlank()) Text(description)
                        vehicle.vehicleText("plate").takeIf { it.isNotBlank() }?.let {
                            Text("Plate: $it", style = MaterialTheme.typography.bodyMedium)
                        }
                        val primary = vehicle.optBoolean("is_legacy_primary")
                        val status = when (vehicle.vehicleText("review_status")) {
                            "approved" -> "Approved"
                            "pending" -> "Pending approval"
                            "changes_requested" -> "Changes requested"
                            "rejected" -> "Not approved"
                            else -> "Review status unavailable"
                        }
                        Text(if (primary) "Original registration: $status (imported record)" else status,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            TextButton(onClick = { refresh++; onRefreshProfile() }, enabled = !loading) {
                Text(if (failed) "Try again" else "Refresh vehicles")
            }
            if (data?.optBoolean("registration_enabled") == true && !failed) {
                Button(onClick = { adding = true }, enabled = !loading,
                    modifier = Modifier.fillMaxWidth()) { Text("Add New Vehicle") }
            } else {
                Text("Additional vehicle registration is not available for this account yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (adding) {
        PartnerVehicleRegistration(token, onDismiss = { adding = false },
            onSubmitted = { adding = false; refresh++; onRefreshProfile() })
    }
}

@Composable
private fun PartnerVehicleRegistration(token: String, onDismiss: () -> Unit, onSubmitted: () -> Unit) {
    val scope = rememberCoroutineScope()
    val types = listOf("motorcycle", "bicycle", "sedan", "crossover", "minivan",
        "pickup", "cargo_van", "long_van")
    var type by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val documents = remember { mutableStateMapOf<String, ByteArray>() }
    val processing = remember { mutableStateMapOf<String, Boolean>() }
    val required = if (type == "bicycle") listOf("front", "side", "back")
        else listOf("or", "cr", "front", "side", "back")
    val labels = mapOf("or" to "Official Receipt (OR)", "cr" to "Certificate of Registration (CR)",
        "front" to "Front vehicle photo", "side" to "Side vehicle photo", "back" to "Back vehicle photo")
    val preparing = processing.values.any { it }
    val validPlate = type == "bicycle" || plate.replace(" ", "").replace("-", "").matches(Regex("[A-Z0-9]{1,24}"))
    val ready = type.isNotBlank() && validPlate && required.all {
        val bytes = documents[it]
        bytes != null && bytes.isNotEmpty() && bytes.size <= 1572864
    } && !preparing && !busy

    Dialog(onDismissRequest = { if (!busy && !preparing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, enabled = !busy && !preparing) { Text("← Back") }
                Text("Vehicle registration", style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider()
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Vehicle type", style = MaterialTheme.typography.titleMedium)
                types.forEach { code ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(type == code, enabled = !busy && !preparing, role = Role.RadioButton) {
                            if (type != code) {
                                type = code
                                plate = ""
                                documents.clear()
                                processing.clear()
                                error = null
                            }
                        }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(type == code, onClick = null)
                        Text(partnerVehicleLabel(code), Modifier.padding(start = 8.dp))
                    }
                }
                if (type.isNotBlank()) {
                    if (type != "bicycle") {
                        OutlinedTextField(value = plate, onValueChange = {
                            plate = it.uppercase(Locale.ROOT).take(30)
                        }, label = { Text("Plate number") }, singleLine = true,
                            enabled = !busy, modifier = Modifier.fillMaxWidth())
                    }
                    Text("Required vehicle documents", style = MaterialTheme.typography.titleMedium)
                    key(type) {
                        required.forEach { field ->
                            key(field) {
                                RiderRegistrationDocumentPicker(
                                    title = labels.getValue(field),
                                    hint = "Take a clear photo or upload an image.",
                                    selected = documents.containsKey(field),
                                    enabled = !busy && !preparing,
                                    onProcessingChanged = { processing[field] = it },
                                    onImageReady = { bytes ->
                                        if (bytes.size <= 1572864 && bytes.isNotEmpty()) {
                                            documents[field] = bytes
                                            error = null
                                        } else {
                                            documents.remove(field)
                                            error = "Image is too large. Choose a smaller photo."
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Text("AYOO will review your vehicle documents before approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Surface(color = MaterialTheme.colorScheme.surface) {
            Button(modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp), enabled = ready, onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        val body = JSONObject().put("vehicle_code", type)
                            .put("plate", if (type == "bicycle") "" else plate.trim())
                        val photos = JSONObject()
                        required.forEach { field ->
                            photos.put(field, android.util.Base64.encodeToString(documents.getValue(field), android.util.Base64.NO_WRAP))
                        }
                        body.put("documents", photos)
                        RiderApiClient.registerPartnerVehicle(token, body)
                        onSubmitted()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "Unable to submit the vehicle."
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "Submitting…" else "Submit for Approval") }
            }
        }
        }
    }
}

@Composable
internal fun RiderExpressSettings(token: String, onStatusChanged: (Boolean?) -> Unit) {
    val scope = rememberCoroutineScope()
    var data by remember(token) { mutableStateOf<JSONObject?>(null) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    var busy by remember(token) { mutableStateOf(false) }
    var revision by remember(token) { mutableIntStateOf(0) }
    LaunchedEffect(token,revision) {
        try {
            data = RiderApiClient.express(token,"profile")
            onStatusChanged(data?.optJSONObject("profile")?.optInt("opted_in") == 1)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
            onStatusChanged(null)
        } finally {
            busy = false
        }
    }
    val profile = data?.optJSONObject("profile")
    val approvedVehicles = data?.optJSONArray("approved_vehicles").expressObjects()
    var chosenVehicle by remember(token) { mutableStateOf<Long?>(null) }
    val enabled = profile?.optInt("opted_in") == 1
    val selected = chosenVehicle ?: profile?.optLong("id") ?: approvedVehicles.firstOrNull()?.optLong("id")
    fun save(action: String, body: JSONObject) {
        busy = true
        error = null
        scope.launch {
            try {
                RiderApiClient.express(token,action,body)
                chosenVehicle = null
                revision++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not update Express."
                busy = false
            }
        }
    }
    RiderMyVehicles(token) { revision++ }
    Spacer(Modifier.height(12.dp))
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("AYOO Express", style = MaterialTheme.typography.titleMedium)
            if (approvedVehicles.isEmpty()) {
                Text("An approved vehicle is required to receive Express jobs.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Vehicle for Express", style = MaterialTheme.typography.labelLarge)
                approvedVehicles.forEach { item ->
                    val id = item.optLong("id")
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected == id,
                        enabled = !busy && !enabled, role = Role.RadioButton) { chosenVehicle = id }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == id, onClick = null)
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(partnerVehicleLabel(item.optString("vehicle_code")))
                            Text(item.optString("plate"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Accept AYOO Express", Modifier.weight(1f))
                Switch(checked = enabled, enabled = (enabled || selected != null) && !busy,
                    onCheckedChange = { save("opt_in",JSONObject().put("enabled",it).put("vehicle_id", selected ?: 0L)) })
            }
            if (!enabled && (data?.optLong("selected_vehicle_id") ?: 0L) > 0L) {
                TextButton(enabled = !busy && data?.optString("online_status") == "offline", onClick = {
                    save("opt_in", JSONObject().put("enabled", false))
                }) { Text("Use primary vehicle") }
            }
            Text("Go offline before switching to another vehicle.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !busy, onClick = { revision++ }) { Text("Refresh") }
            }
        }
    }
}

@Composable
internal fun RiderExpressBookingPreference(
    token: String,
    preferencesSupported: Boolean,
    onStatusChanged: (Boolean?) -> Unit,
    onManageVehicles: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var data by remember(token) { mutableStateOf<JSONObject?>(null) }
    var busy by remember(token) { mutableStateOf(true) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    var revision by remember(token) { mutableIntStateOf(0) }
    LaunchedEffect(token, revision) {
        busy = true
        try {
            data = RiderApiClient.express(token, "profile")
            onStatusChanged(data?.optJSONObject("profile")?.optInt("opted_in") == 1)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Unable to load Express preference."
            onStatusChanged(null)
        } finally { busy = false }
    }
    val profile = data?.optJSONObject("profile")
    val checked = profile?.optInt("opted_in") == 1
    RiderBookingSwitchRow("AYOO Express", "Parcels and documents", checked,
        enabled = preferencesSupported && !busy && error == null && profile != null) { enabled ->
        busy = true
        scope.launch {
            try {
                RiderApiClient.express(token, "opt_in", JSONObject().put("enabled", enabled).put("booking_preference", true))
                revision++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not update Express."
                busy = false
            }
        }
    }
    if (data != null && profile == null) {
        TextButton(onClick = onManageVehicles, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Choose an approved vehicle") }
    } else if ((data?.optLong("selected_vehicle_id") ?: 0L) > 0L) {
        TextButton(onClick = onManageVehicles, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Manage Express vehicle") }
    }
    error?.let {
        Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        TextButton(onClick = { revision++ }, enabled = !busy) { Text("Retry") }
    }
}

@Composable
internal fun RiderExpressShortcut(token: String, showActive: Boolean, onOpen: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember(token,showActive) { mutableStateOf(false) }
    LaunchedEffect(token,showActive,lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    visible = if (showActive) RiderApiClient.express(token,"jobs").optJSONObject("active") != null
                    else RiderApiClient.express(token,"profile").optJSONObject("profile")?.optInt("opted_in") == 1
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Keep the most recent shortcut state during a brief connection loss.
                }
                delay(15000)
            }
        }
    }
    if (visible) {
        FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).heightIn(min = 48.dp)) {
            Text(if (showActive) "Active Express delivery" else "AYOO Express jobs")
        }
    }
}

@Composable
internal fun RiderExpressJobs(
    token: String,
    showActive: Boolean,
    onAccepted: () -> Unit,
    onNavigate: (Double,Double,String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    var data by remember(token) { mutableStateOf<JSONObject?>(null) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    var loadError by remember(token) { mutableStateOf<String?>(null) }
    var confirm by remember(token) { mutableStateOf<JSONObject?>(null) }
    var busy by remember(token) { mutableStateOf(false) }
    var reload by remember(token) { mutableIntStateOf(0) }
    LaunchedEffect(token,lifecycle,reload) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    data = RiderApiClient.express(token,"jobs")
                    loadError = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    loadError = e.message
                }
                delay(8000)
            }
        }
    }
    fun submit(action: String, body: JSONObject) {
        busy = true
        error = null
        scope.launch {
            try {
                RiderApiClient.express(token,action,body)
                reload++
                if (action == "accept") onAccepted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
                reload++
            } finally {
                busy = false
            }
        }
    }
    val active = data?.optJSONObject("active")
    val booking = active?.takeIf { showActive }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        (error ?: loadError)?.let { Text(it,color = MaterialTheme.colorScheme.error) }
        if (data == null && loadError == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (showActive && booking == null && data != null) Text("No active Express delivery.")
        if (!showActive && data != null) {
            val jobs = data?.optJSONArray("jobs").expressObjects()
            data?.optDouble("pickup_radius_km", Double.NaN)?.takeIf { it.isFinite() }?.let { radius ->
                Text("Pickup search · ${String.format(Locale.US, "%.1f", radius)} km", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (jobs.isEmpty()) Text("No matching Express jobs nearby.")
            jobs.forEach { row ->
                val jobId = row.optLong("id")
                var requirementsConfirmed by remember(jobId) { mutableStateOf(false) }
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("EX-${row.optLong("id")} · ${row.optString("vehicle_label")}",style = MaterialTheme.typography.titleMedium)
                        Text("${row.optDouble("pickup_km")} km to pickup · ${row.optInt("distance_m") / 1000.0} km delivery")
                        val info = row.getJSONObject("details")
                        val required = info.optJSONArray("options")?.let { items ->
                            (0 until items.length()).any { items.optString(it) in listOf("loading_help", "thermal_bag") }
                        } == true
                        Text("${info.optInt("weight_grams") / 1000.0} kg · ${info.optInt("stop_count")} extra stops")
                        ExpressJobEarnings(row, data?.optInt("commission_due_cents") ?: 0)
                        info.optJSONArray("options")?.let { extras ->
                            for (index in 0 until extras.length()) expressServiceLabel(extras.optString(index)).takeIf { it.isNotBlank() }?.let { Text(it) }
                        }
                        if (info.optInt("wait_minutes") > 0) Text("Waiting time · ${info.optInt("wait_minutes")} min")
                        riderExpressSchedule(row)?.let { Text("Pickup $it") }
                        if (row.optInt("cod_cents") > 0) Text("Parcel COD · ${riderExpressMoney(row.optInt("cod_cents"))}")
                        if (required) Row(Modifier.fillMaxWidth().selectable(requirementsConfirmed, role = Role.Checkbox) { requirementsConfirmed = !requirementsConfirmed }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(requirementsConfirmed, onCheckedChange = null)
                            Text("I can provide the requested add-ons.")
                        }
                        Button(enabled = !busy && (!required || requirementsConfirmed),onClick = { submit("accept",JSONObject().put("id",jobId).put("requirements_confirmed",requirementsConfirmed)) }) { Text("Accept delivery") }
                    }
                }
            }
        }
        if (booking != null) {
            val details = booking.getJSONObject("details")
            val points = details.optJSONArray("stops").expressObjects()
            val step = booking.optInt("next_stop")
            val last = points.lastIndex
            val point = points.getOrNull(step)
            val label = when (step) { 0 -> "Pickup"; last -> "Drop-off"; else -> "Stop $step" }
            val prepaid = booking.optString("payment_method", "cash") != "cash"
            val collectsFee = !prepaid && (if (booking.optString("payer") == "pickup") step == 0 else step == last)
            val fee = if (collectsFee) booking.optInt("fee_cents") + booking.optInt("tip_cents") else 0
            val cod = if (step == last) booking.optInt("cod_cents") else 0
            Text("EX-${booking.optLong("id")} · $label",style = MaterialTheme.typography.titleLarge)
            ExpressJobEarnings(booking, data?.optInt("commission_due_cents") ?: 0, showPayment = false)
            Text(details.optString("parcel"))
            if (step == 0) riderExpressSchedule(booking)?.let { Text("Pickup $it") }
            details.optString("notes").takeIf { it.isNotBlank() }?.let { Text(it) }
            val extras = details.optJSONArray("options")
            if (extras != null) for (index in 0 until extras.length()) {
                val text = expressServiceLabel(extras.optString(index))
                if (text.isNotBlank()) Text(text,color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (details.optInt("wait_minutes") > 0) Text("Extra waiting · ${details.optInt("wait_minutes")} min")
            if (point != null) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(point.optString("address"),style = MaterialTheme.typography.titleMedium)
                        Text(point.optString("name"))
                        OutlinedButton(onClick = { onNavigate(point.getDouble("latitude"),point.getDouble("longitude"),label) }) { Text("Navigate") }
                        listOf("phone" to "Call contact", "alternate_phone" to "Call alternate number").forEach { (key, text) ->
                            val phone = point.optString(key)
                            if (phone.isNotBlank()) TextButton(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone,null)))
                            } catch (_: android.content.ActivityNotFoundException) {
                                error = "Dialer is unavailable. $phone"
                            }
                            }) { Text(text) }
                        }
                    }
                }
                if (fee > 0) Text("Collect delivery fee and tip · ${riderExpressMoney(fee)}")
                if (prepaid) Text("Delivery fee paid online")
                if (cod > 0) Text("Collect parcel COD · ${riderExpressMoney(cod)}")
                val actionLabel = when (step) { 0 -> "Confirm pickup"; last -> "Complete delivery"; else -> "Complete stop" }
                val payload = JSONObject().put("id",booking.getLong("id")).put("stop",step)
                Button(enabled = !busy,onClick = {
                    if (fee + cod > 0) confirm = payload.put("cash_cents",fee+cod)
                    else submit("stop",payload)
                },modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(actionLabel) }
            }
        }
    }
    confirm?.let { payload ->
        AlertDialog(onDismissRequest = { confirm = null },title = { Text("Confirm cash received") },
            text = { Text("Did you receive ${riderExpressMoney(payload.getInt("cash_cents"))}?") },
            confirmButton = { Button(onClick = { confirm = null; submit("stop",payload.put("cash_received",true)) }) { Text("Cash received") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Back") } })
    }
}
