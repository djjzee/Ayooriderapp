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

private fun riderExpressSchedule(row: JSONObject): String? {
    if (row.isNull("scheduled_at")) return null
    val utc = SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val local = SimpleDateFormat("MMM d · h:mm a",Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Manila") }
    return utc.parse(row.getString("scheduled_at"))?.let(local::format)
}

private fun partnerVehicleLabel(code: String): String = when (code.lowercase(Locale.ROOT)) {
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
private fun RiderMyVehicles(token: String) {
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
            TextButton(onClick = { refresh++ }, enabled = !loading) {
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
            Text("Vehicle switching will be available after the new approval and dispatch system is ready.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (adding) {
        PartnerVehicleRegistration(token, onDismiss = { adding = false },
            onSubmitted = { adding = false; refresh++ })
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

    AlertDialog(
        onDismissRequest = { if (!busy && !preparing) onDismiss() },
        title = { Text("Add New Vehicle") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Use your existing AYOO account. Only the new vehicle details and documents are needed.")
                Text("Vehicle type", style = MaterialTheme.typography.titleMedium)
                types.forEach { code ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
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
                    Text("AYOO will review the documents and your license eligibility before approval. This vehicle cannot receive jobs yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = ready, onClick = {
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
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy && !preparing) { Text("Cancel") }
        }
    )
}

@Composable
internal fun RiderExpressSettings(token: String) {
    val scope = rememberCoroutineScope()
    var data by remember(token) { mutableStateOf<JSONObject?>(null) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    var editing by remember(token) { mutableStateOf(false) }
    var busy by remember(token) { mutableStateOf(false) }
    var revision by remember(token) { mutableIntStateOf(0) }
    LaunchedEffect(token,revision) {
        try {
            data = RiderApiClient.express(token,"profile")
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        } finally {
            busy = false
        }
    }
    val profile = data?.optJSONObject("profile")
    val vehicles = data?.optJSONArray("vehicles").expressObjects()
    fun save(action: String, body: JSONObject) {
        busy = true
        error = null
        scope.launch {
            try {
                RiderApiClient.express(token,action,body)
                editing = false
                revision++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not update Express."
                busy = false
            }
        }
    }
    RiderMyVehicles(token)
    Spacer(Modifier.height(12.dp))
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("AYOO Express", style = MaterialTheme.typography.titleMedium)
            val approved = profile?.optString("review_status") == "approved"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Accept AYOO Express", Modifier.weight(1f))
                Switch(checked = profile?.optInt("opted_in") == 1, enabled = approved && !busy,
                    onCheckedChange = { save("opt_in",JSONObject().put("enabled",it)) })
            }
            if (profile != null) {
                val label = vehicles.firstOrNull { it.optString("code") == profile.optString("vehicle_code") }?.optString("label").orEmpty()
                Text("$label · ${profile.optString("plate")}")
                Text(when (profile.optString("review_status")) {
                    "approved" -> "Vehicle approved"
                    "rejected" -> "Vehicle not approved"
                    else -> "Waiting for vehicle approval"
                }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (data != null) {
                OutlinedButton(enabled = !busy, onClick = { editing = true }) {
                    Text(if (profile == null) "Register vehicle" else "Edit vehicle")
                }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(enabled = !busy, onClick = { revision++ }) { Text("Refresh") }
            }
        }
    }
    if (editing) {
        var selected by remember { mutableStateOf(profile?.optString("vehicle_code").orEmpty()) }
        var plate by remember { mutableStateOf(profile?.optString("plate").orEmpty()) }
        var bag by remember { mutableStateOf(profile?.optInt("thermal_bag") == 1) }
        AlertDialog(
            onDismissRequest = { if (!busy) editing = false },
            title = { Text("Express vehicle") },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    vehicles.forEach { vehicle ->
                        val code = vehicle.getString("code")
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected == code, enabled = !busy, role = Role.RadioButton) { selected = code },
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected == code, onClick = null)
                            Text("${vehicle.getString("label")} · ${vehicle.getInt("capacity_kg")} kg", Modifier.padding(start = 10.dp))
                        }
                    }
                    OutlinedTextField(plate,{ plate = it },label = { Text("Vehicle plate") },singleLine = true,enabled = !busy)
                    if (selected == "motorcycle") Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(bag, { bag = it }, enabled = !busy)
                        Text("I have a thermal bag")
                    }
                    error?.let { Text(it,color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(enabled = !busy && selected.isNotBlank() && plate.isNotBlank(), onClick = {
                    save("register",JSONObject().put("vehicle",selected).put("plate",plate).put("thermal_bag",bag))
                }) { Text(if (busy) "Saving…" else "Submit for review") }
            },
            dismissButton = { TextButton(enabled = !busy,onClick = { editing = false }) { Text("Back") } }
        )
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
    onBack: () -> Unit,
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
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text(if (showActive) "Express delivery" else "AYOO Express jobs",style = MaterialTheme.typography.headlineSmall)
        (error ?: loadError)?.let { Text(it,color = MaterialTheme.colorScheme.error) }
        if (data == null && loadError == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (showActive && booking == null && data != null) Text("No active Express delivery.")
        if (!showActive && data != null) {
            val jobs = data?.optJSONArray("jobs").expressObjects()
            if (jobs.isEmpty()) Text("No matching Express jobs nearby.")
            jobs.forEach { row ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("EX-${row.optLong("id")} · ${row.optString("vehicle_label")}",style = MaterialTheme.typography.titleMedium)
                        Text("${row.optDouble("pickup_km")} km to pickup · ${row.optInt("distance_m") / 1000.0} km delivery")
                        val info = row.getJSONObject("details")
                        Text("${info.optInt("weight_grams") / 1000.0} kg · ${info.optInt("stop_count")} extra stops")
                        Text("Delivery fee and tip · ${riderExpressMoney(row.optInt("fee_cents") + row.optInt("tip_cents"))}")
                        riderExpressSchedule(row)?.let { Text("Pickup $it") }
                        if (row.optInt("cod_cents") > 0) Text("Parcel COD · ${riderExpressMoney(row.optInt("cod_cents"))}")
                        Button(enabled = !busy,onClick = { submit("accept",JSONObject().put("id",row.getLong("id"))) }) { Text("Accept delivery") }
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
            val collectsFee = if (booking.optString("payer") == "pickup") step == 0 else step == last
            val fee = if (collectsFee) booking.optInt("fee_cents") + booking.optInt("tip_cents") else 0
            val cod = if (step == last) booking.optInt("cod_cents") else 0
            Text("EX-${booking.optLong("id")} · $label",style = MaterialTheme.typography.titleLarge)
            Text(details.optString("parcel"))
            if (step == 0) riderExpressSchedule(booking)?.let { Text("Pickup $it") }
            details.optString("notes").takeIf { it.isNotBlank() }?.let { Text(it) }
            val extras = details.optJSONArray("options")
            if (extras != null) for (index in 0 until extras.length()) {
                val text = when (extras.optString(index)) {
                    "verify_driver" -> "Show your Rider app profile at pickup"
                    "thermal_bag" -> "Thermal bag preferred"
                    "fragile" -> "Fragile parcel"
                    "loading_help" -> "Loading help requested"
                    else -> ""
                }
                if (text.isNotBlank()) Text(text,color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (details.optInt("wait_minutes") > 0) Text("Extra waiting · ${details.optInt("wait_minutes")} min")
            if (point != null) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(point.optString("address"),style = MaterialTheme.typography.titleMedium)
                        Text(point.optString("name"))
                        val phone = point.optString("phone")
                        OutlinedButton(onClick = { onNavigate(point.getDouble("latitude"),point.getDouble("longitude"),label) }) { Text("Navigate") }
                        if (phone.isNotBlank()) TextButton(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone,null)))
                            } catch (_: android.content.ActivityNotFoundException) {
                                error = "Dialer is unavailable. $phone"
                            }
                        }) { Text("Call contact") }
                    }
                }
                if (fee > 0) Text("Collect delivery fee and tip · ${riderExpressMoney(fee)}")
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
