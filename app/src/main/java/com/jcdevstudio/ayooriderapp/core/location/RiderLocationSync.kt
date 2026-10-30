package com.jcdevstudio.ayooriderapp.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mandatory foreground location sync for an authenticated AYOO Rider.
 *
 * A rider account is a delivery/tracking account, so location is required while
 * the app is in use regardless of the Online/Offline availability toggle.
 */
data class RiderLocationSyncState(
    val shouldTrack: Boolean = false,
    val permissionGranted: Boolean = false,
    val gpsEnabled: Boolean = false,
    val tracking: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val bearingDegrees: Float? = null,
    val lastSyncedAtMillis: Long? = null,
    val serviceAreaAvailable: Boolean? = null,
    val serviceAreaCity: String? = null,
    val message: String = "Location is required for AYOO Rider."
)

@Composable
fun rememberRiderLocationSync(
    session: RiderSessionManager,
    statusKey: Int
): RiderLocationSyncState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationManager = remember {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    fun permissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun locationEnabled(): Boolean = runCatching {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }.getOrDefault(false)

    val token = session.token
    val shouldTrack = !token.isNullOrBlank()
    var hasPermission by remember { mutableStateOf(permissionGranted()) }
    var gpsEnabled by remember { mutableStateOf(locationEnabled()) }
    var permissionRequested by remember { mutableStateOf(false) }
    var backgroundServiceRequested by remember { mutableStateOf(false) }
    var state by remember {
        mutableStateOf(
            RiderLocationSyncState(
                shouldTrack = shouldTrack,
                permissionGranted = hasPermission,
                gpsEnabled = gpsEnabled,
                tracking = false,
                message = "Checking rider location…"
            )
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionRequested = true
        hasPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            permissionGranted()
        gpsEnabled = locationEnabled()
        state = state.copy(
            shouldTrack = shouldTrack,
            permissionGranted = hasPermission,
            gpsEnabled = gpsEnabled,
            tracking = shouldTrack && hasPermission && gpsEnabled,
            message = when {
                !hasPermission -> "Location permission is required to use AYOO Rider."
                !gpsEnabled -> "Turn on Location/GPS to use AYOO Rider."
                else -> "Waiting for your location…"
            }
        )
    }

    // Keep permission/provider state current, including when returning from Android Settings.
    LaunchedEffect(token, statusKey) {
        if (!shouldTrack && backgroundServiceRequested) {
            RiderLocationService.setRunning(context, false)
            backgroundServiceRequested = false
        }
        while (shouldTrack) {
            hasPermission = permissionGranted()
            gpsEnabled = locationEnabled()
            val riderStatus = session.rider()?.onlineStatus
            // Keep the service alive while Online/Busy even if Android briefly
            // cycles its provider; it will resume fixes when GPS returns.
            val needsBackgroundService = riderStatus in listOf("online", "busy") && hasPermission
            if (needsBackgroundService != backgroundServiceRequested) {
                RiderLocationService.setRunning(context, needsBackgroundService)
                backgroundServiceRequested = needsBackgroundService
            }
            state = state.copy(
                shouldTrack = true,
                permissionGranted = hasPermission,
                gpsEnabled = gpsEnabled,
                tracking = state.tracking && hasPermission && gpsEnabled,
                message = when {
                    !hasPermission -> "Location permission is required to use AYOO Rider."
                    !gpsEnabled -> "Turn on Location/GPS to use AYOO Rider."
                    state.latitude == null -> "Waiting for your location…"
                    else -> state.message
                }
            )
            if (!hasPermission && !permissionRequested) {
                permissionRequested = true
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            delay(1_200)
        }
    }

    DisposableEffect(shouldTrack, hasPermission, gpsEnabled, token, statusKey) {
        if (!shouldTrack || !hasPermission || !gpsEnabled || token.isNullOrBlank()) {
            onDispose { }
        } else {
            var lastUploadElapsed = 0L
            var cachedServiceAvailable: Boolean? = true
            var cachedServiceCity: String? = "Philippines"

            fun handleLocation(location: Location) {
                val now = SystemClock.elapsedRealtime()
                if (lastUploadElapsed != 0L && now - lastUploadElapsed < 7_500L) return
                lastUploadElapsed = now

                state = state.copy(
                    shouldTrack = true,
                    permissionGranted = true,
                    gpsEnabled = true,
                    tracking = true,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                    bearingDegrees = if (location.hasBearing()) location.bearing else null,
                    message = "Location active"
                )

                scope.launch {
                    try {
                        RiderApiClient.updateLocation(
                            token = token,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() },
                            recordedAtSeconds = System.currentTimeMillis() / 1000L
                        )
                        state = state.copy(
                            lastSyncedAtMillis = System.currentTimeMillis(),
                            serviceAreaAvailable = cachedServiceAvailable,
                            serviceAreaCity = cachedServiceCity,
                            message = "Location active • Nationwide"
                        )
                    } catch (e: Exception) {
                        state = state.copy(message = e.message ?: "Unable to sync rider location.")
                    }
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) = handleLocation(location)
            }

            try {
                val providers = buildList {
                    if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
                    if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
                }

                if (providers.isEmpty()) {
                    state = state.copy(gpsEnabled = false, tracking = false, message = "Turn on Location/GPS to use AYOO Rider.")
                } else {
                    providers.forEach { provider ->
                        locationManager.getLastKnownLocation(provider)?.let(::handleLocation)
                        locationManager.requestLocationUpdates(
                            provider,
                            15_000L, // Keep GPS fresh for server's 120s eligibility even when parked.
                            0f,       // A 5-meter movement requirement could leave stationary riders without new fixes.
                            listener,
                            Looper.getMainLooper()
                        )
                    }
                    state = state.copy(gpsEnabled = true, tracking = true)
                }
            } catch (_: SecurityException) {
                hasPermission = false
                state = state.copy(
                    permissionGranted = false,
                    tracking = false,
                    message = "Location permission is required to use AYOO Rider."
                )
            } catch (e: Exception) {
                state = state.copy(
                    tracking = false,
                    message = e.message ?: "Unable to start rider location."
                )
            }

            onDispose {
                try {
                    locationManager.removeUpdates(listener)
                } catch (_: Exception) {
                }
            }
        }
    }

    return state
}
