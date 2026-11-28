package com.jcdevstudio.ayooriderapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private fun validRiderPoint(p: LatLng): Boolean =
    p.latitude in 4.0..22.0 && p.longitude in 116.0..127.0

private suspend fun lookupRegistrationAddress(mode: String, text: String = "", point: LatLng? = null): List<RiderPickedAddress> =
    withContext(Dispatchers.IO) {
        val uri = Uri.parse(AppEnvironment.apiBaseUrl.trimEnd('/') + "/location/address_lookup.php").buildUpon()
            .appendQueryParameter("mode", mode)
        if (text.isNotBlank()) uri.appendQueryParameter("text", text)
        if (point != null) {
            uri.appendQueryParameter("lat", point.latitude.toString())
            uri.appendQueryParameter("lng", point.longitude.toString())
        }
        val connection = URL(uri.build().toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 12000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode !in 200..299) error("Address lookup unavailable")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (!json.optBoolean("ok")) error("Address lookup unavailable")
            val rows = json.optJSONArray("results")
            buildList {
                if (rows != null) for (i in 0 until minOf(rows.length(), 5)) {
                    val item = rows.optJSONObject(i) ?: continue
                    val lat = item.optDouble("lat")
                    val lng = item.optDouble("lng")
                    val label = item.optString("formatted").trim()
                    if (lat in 4.0..22.0 && lng in 116.0..127.0 && label.isNotBlank())
                        add(RiderPickedAddress(label, lat, lng))
                }
            }
        } finally {
            connection.disconnect()
        }
    }

@Composable
internal fun RiderNativeAddressPicker(
    initialAddress: RiderPickedAddress?,
    onBack: () -> Unit,
    onSelected: (RiderPickedAddress) -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val mapView = remember { createRiderFreeMapView(context) }
    RiderFreeMapLifecycle(mapView)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var ready by remember { mutableStateOf(false) }
    var mapFailed by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(initialAddress != null) }
    var point by remember { mutableStateOf<LatLng?>(initialAddress?.let { LatLng(it.latitude, it.longitude) }) }
    var candidate by remember { mutableStateOf(initialAddress) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<RiderPickedAddress>()) }
    var searching by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var locationRequested by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }

    fun moveTo(p: LatLng, address: RiderPickedAddress? = null) {
        if (!validRiderPoint(p)) { message = "Choose a location in the Philippines."; return }
        val m = map ?: return
        revision++
        selected = true
        candidate = address
        point = p
        moving = false
        message = null
        m.moveCamera(CameraUpdateFactory.newLatLngZoom(p, 17.0))
    }
    fun locate() {
        if (locating || confirming) return
        val requestedAt = revision
        locating = true
        scope.launch {
            try {
                val location = resolveRiderRegistrationLocation(context)
                if (revision == requestedAt) {
                    if (location == null) message = "GPS unavailable. Move the map to your address."
                    else moveTo(LatLng(location.first, location.second))
                }
            } catch (_: Exception) {
                message = "GPS unavailable. Move the map to your address."
            } finally { locating = false }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate()
        else message = "Move the map to your address."
    }
    fun requestLocation() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun loadStyle(m: MapLibreMap) {
        ready = false
        mapFailed = false
        m.setStyle("https://tiles.openfreemap.org/styles/liberty") {
            ready = true
            mapFailed = false
        }
    }
    DisposableEffect(mapView) {
        val failure = MapView.OnDidFailLoadingMapListener { _ -> if (!ready) mapFailed = true }
        mapView.addOnDidFailLoadingMapListener(failure)
        onDispose { mapView.removeOnDidFailLoadingMapListener(failure) }
    }
    LaunchedEffect(ready) {
        if (ready && !locationRequested && initialAddress == null) {
            locationRequested = true
            requestLocation()
        }
    }
    BackHandler { if (!confirming) onBack() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, enabled = !confirming) { Text("← Back", fontSize = 16.sp) }
                Text("Pin your address", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = query, onValueChange = { query = it; results = emptyList() },
                    modifier = Modifier.weight(1f), singleLine = true, enabled = !searching && !confirming,
                    placeholder = { Text("Search address") })
                Spacer(Modifier.width(8.dp))
                Button(enabled = query.trim().length >= 3 && !searching && !confirming && ready, onClick = {
                    keyboard?.hide()
                    searching = true
                    message = null
                    scope.launch {
                        try {
                            results = lookupRegistrationAddress("autocomplete", query.trim())
                            if (results.isEmpty()) message = "No results. Try another address."
                        } catch (_: Exception) { message = "Search unavailable. Move the map to your address." }
                        finally { searching = false }
                    }
                }) { Text(if (searching) "..." else "Search") }
            }
            if (results.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                    results.forEach { result ->
                        TextButton(onClick = {
                            query = result.address
                            results = emptyList()
                            moveTo(LatLng(result.latitude, result.longitude), result)
                        }, modifier = Modifier.fillMaxWidth()) { Text(result.address) }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = {
                    mapView.getMapAsync { m ->
                        map = m
                        configureLightweight2DMap(m)
                        val initialPoint = initialAddress?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(12.8797, 121.774)
                        m.moveCamera(CameraUpdateFactory.newLatLngZoom(initialPoint, if (initialAddress == null) 5.5 else 17.0))
                        m.addOnCameraMoveStartedListener { reason ->
                            moving = true
                            if (reason == 1) {
                                revision++
                                selected = true
                                candidate = null
                            }
                        }
                        m.addOnCameraIdleListener {
                            moving = false
                            val target = m.cameraPosition.target
                            if (selected && target != null) point = target
                        }
                        m.addOnMapClickListener { target ->
                            moveTo(target)
                            true
                        }
                        loadStyle(m)
                    }
                    mapView
                }, modifier = Modifier.fillMaxSize())
                if (ready) {
                    val pinColor = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.align(Alignment.Center).offset(y = (-21).dp).size(34.dp, 42.dp)) {
                        val w = size.width
                        val h = size.height
                        val path = Path().apply {
                            moveTo(w / 2f, h)
                            cubicTo(w * .35f, h * .72f, 0f, h * .46f, 0f, h * .36f)
                            cubicTo(0f, -h * .12f, w, -h * .12f, w, h * .36f)
                            cubicTo(w, h * .46f, w * .65f, h * .72f, w / 2f, h)
                            close()
                        }
                        drawPath(path, pinColor)
                        drawCircle(Color.White, radius = w * .17f, center = androidx.compose.ui.geometry.Offset(w / 2f, h * .32f))
                    }
                    FilledTonalButton(onClick = { requestLocation() }, enabled = !locating && !confirming,
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                        Text(if (locating) "Locating..." else "My location")
                    }
                } else {
                    Surface(Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.surface) {
                        if (mapFailed) Button(onClick = { map?.let { loadStyle(it) } }) { Text("Retry map") }
                        else CircularProgressIndicator(Modifier.padding(16.dp).size(32.dp))
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val current = point
                    val valid = ready && selected && !moving && current != null && validRiderPoint(current) && (map?.cameraPosition?.zoom ?: 0.0) >= 14.0
                    Text(message ?: if (valid) "Adjust the pin to your exact address." else "Zoom in and move the map to your address.", fontSize = 14.sp)
                    Button(modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = valid && !confirming && !locating, onClick = {
                        val p = point ?: return@Button
                        confirming = true
                        keyboard?.hide()
                        scope.launch {
                            try {
                                val match = candidate?.takeIf { kotlin.math.abs(it.latitude - p.latitude) < 0.00015 && kotlin.math.abs(it.longitude - p.longitude) < 0.00015 }
                                val label = match?.address ?: runCatching { lookupRegistrationAddress("reverse", point = p).firstOrNull()?.address }.getOrNull()
                                    ?: String.format(Locale.US, "Pinned location %.6f, %.6f", p.latitude, p.longitude)
                                if (point == p && !moving) onSelected(RiderPickedAddress(label, p.latitude, p.longitude))
                                else message = "Pin moved. Confirm again."
                            } finally { confirming = false }
                        }
                    }) { Text(if (confirming) "Confirming..." else "Use this address", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
