package com.jcdevstudio.ayooriderapp.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.PolylineOptions
import com.jcdevstudio.ayooriderapp.core.location.RiderLocationSyncState
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.network.RiderDispatchBooking
import com.jcdevstudio.ayooriderapp.core.network.RiderDispatchOffer
import com.jcdevstudio.ayooriderapp.core.network.RiderDemandPoint
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import com.jcdevstudio.ayooriderapp.model.RiderDashboard
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import com.google.android.libraries.navigation.NavigationApi
import com.google.android.libraries.navigation.NavigationView
import com.google.android.libraries.navigation.Navigator
import com.google.android.libraries.navigation.RoutingOptions
import com.google.android.libraries.navigation.CustomRoutesOptions
import com.google.android.libraries.navigation.Waypoint
import com.jcdevstudio.ayooriderapp.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val RiderPink: Color @Composable get() = MaterialTheme.colorScheme.primary
private val RiderPinkDeep: Color @Composable get() = MaterialTheme.colorScheme.primary
private val RiderPinkSoft: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
private val RiderPurple: Color @Composable get() = MaterialTheme.colorScheme.secondary
private val RiderInk: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val RiderMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val RiderGreen: Color @Composable get() = AyooTheme.colors.success
private val RiderSuccessFilled: Color @Composable get() = AyooTheme.colors.successFilled

@Composable
internal fun RiderMapHomeScreen(
    session: RiderSessionManager,
    refreshTick: Int,
    locationSync: RiderLocationSyncState,
    onRefresh: () -> Unit,
    onOpenJobs: () -> Unit,
    onOpenNotifications: () -> Unit,
    darkMode: Boolean,
    autoAcceptEnabled: Boolean,
    defaultNavigation: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val navigationView = remember {
        NavigationView(context).apply {
            onCreate(Bundle())
            onStart()
            onResume()
        }
    }
    var map by remember { mutableStateOf<GoogleMap?>(null) }
    var riderLocationMarker by remember { mutableStateOf<Marker?>(null) }
    var homeNavigator by remember { mutableStateOf<Navigator?>(null) }
    var guidanceActive by remember { mutableStateOf(false) }
    var guidanceStarting by remember { mutableStateOf(false) }
    var headingUpEnabled by remember { mutableStateOf(false) }
    var dashboard by remember { mutableStateOf<RiderDashboard?>(null) }
    var availableOrders by remember { mutableStateOf<List<RiderOrder>>(emptyList()) }
    var availabilityMessage by remember { mutableStateOf<String?>(null) }
    var activeOrder by remember { mutableStateOf<RiderOrder?>(null) }
    var incomingOrder by remember { mutableStateOf<RiderOrder?>(null) }
    var sharedTrip by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var sharedOrders by remember { mutableStateOf<List<RiderOrder>>(emptyList()) }
    var dispatchOffer by remember { mutableStateOf<RiderDispatchOffer?>(null) }
    // Suppress in-flight refresh responses after a successful Ignore. Server
    // history persists this across app restarts; keys include the service.
    var ignoredHomeBookings by remember(session.token) { mutableStateOf<Set<String>>(emptySet()) }
    var queuedDispatchBooking by remember { mutableStateOf<RiderDispatchBooking?>(null) }
    var ignoredOrderIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var routePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var actionLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sheetExpanded by remember { mutableStateOf(true) }
    var sheetDragDistance by remember { mutableStateOf(0f) }
    var showShopping by remember { mutableStateOf(false) }
    if(showShopping && activeOrder != null) RiderShoppingDialog(session.token.orEmpty(),activeOrder!!.id) { showShopping=false }
    var showCancelDialog by remember { mutableStateOf(false) }
    var autoAcceptingId by remember { mutableStateOf<Long?>(null) }
    var handoverWaitingOrderId by remember { mutableStateOf<Long?>(null) }
    var deliveryLocationError by remember { mutableStateOf<String?>(null) }
    var demandHeatmapEnabled by remember { mutableStateOf(false) }
    var demandPoints by remember { mutableStateOf<List<RiderDemandPoint>>(emptyList()) }
    var showIdentityVerification by remember { mutableStateOf(false) }
    var onlineActivationError by remember { mutableStateOf<String?>(null) }
    com.jcdevstudio.ayooriderapp.core.update.DeferAppUpdates(loading || activeOrder != null || actionLoading || showIdentityVerification || guidanceStarting || guidanceActive || showShopping || showCancelDialog)

    suspend fun refreshData(showLoader: Boolean = false) {
        val token = session.token ?: return
        if (showLoader) loading = true
        try {
            sharedTrip = RiderApiClient.loadSharedTrip(token)
            val dispatch = RiderApiClient.loadDispatchState(token)
            dispatchOffer = dispatch.offer?.takeUnless { "${it.booking.service}:${it.booking.id}" in ignoredHomeBookings }
            queuedDispatchBooking = dispatch.queuedBooking
            val loadedDashboard = RiderApiClient.loadDashboard(token)
            dashboard = loadedDashboard
            session.updateOnlineStatus(loadedDashboard.rider.onlineStatus)
            val mine = RiderApiClient.loadMyOrders(token)
            sharedOrders = mine
            activeOrder = mine.firstOrNull { it.status in setOf("rider_assigned", "picked_up", "on_the_way") }
            if (handoverWaitingOrderId != null && (activeOrder?.id != handoverWaitingOrderId || activeOrder?.status != "rider_assigned")) {
                handoverWaitingOrderId = null
            }
            availableOrders = if (loadedDashboard.rider.onlineStatus == "online" && activeOrder == null) {
                val availability = RiderApiClient.loadAvailableOrdersWithStatus(token)
                availabilityMessage = availability.message
                availability.orders.sortedWith(compareBy(nullsLast()) { it.riderToStoreKm })
            } else {
                availabilityMessage = null
                emptyList()
            }
            // The backend is authoritative: the app never selects or auto-accepts a rider job.
            incomingOrder = null
            if(demandHeatmapEnabled)runCatching{RiderApiClient.loadDemandHeatmap(token)}.onSuccess{demandPoints=it}
            error = null
        } catch (e: Exception) {
            error = e.message ?: "Unable to refresh rider jobs."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(refreshTick) {
        refreshData(true)
        while (true) {
            delay(10_000)
            refreshData(false)
        }
    }

    DisposableEffect(navigationView) {
        onDispose {
            homeNavigator?.stopGuidance()
            homeNavigator?.clearDestinations()
            navigationView.onPause()
            navigationView.onStop()
            navigationView.onDestroy()
        }
    }

    val status = dashboard?.rider?.onlineStatus ?: session.rider()?.onlineStatus ?: "offline"
    val isOnline = status == "online" || status == "busy"
    val current = if (locationSync.latitude != null && locationSync.longitude != null) LatLng(locationSync.latitude, locationSync.longitude) else null
    val mapOrder = activeOrder ?: incomingOrder
    val pickup = mapOrder?.store?.let { store -> if (store.latitude != null && store.longitude != null) LatLng(store.latitude, store.longitude) else null }
    val dropoff = mapOrder?.let { order -> if (order.deliveryLatitude != null && order.deliveryLongitude != null) LatLng(order.deliveryLatitude, order.deliveryLongitude) else null }
    val target = activeOrder?.let { order -> if (order.status == "rider_assigned") pickup else dropoff }

    LaunchedEffect(map, darkMode, guidanceActive) {
        map?.let { ready ->
            configureLightweight2DMap(ready)
            ready.setMapStyle(MapStyleOptions.loadRawResourceStyle(context, if (darkMode) R.raw.map_style_dark else R.raw.map_style_light))
            if(!guidanceActive) flattenMapCamera(ready)
        }
    }

    LaunchedEffect(current, pickup, dropoff, mapOrder?.id, activeOrder?.status, guidanceActive, guidanceStarting) {
        if (guidanceActive || guidanceStarting) {
            routePoints = emptyList()
            return@LaunchedEffect
        }
        routePoints = when {
            activeOrder != null && current != null && target != null -> runCatching {
                RiderApiClient.loadSyncedLiveRoute(session.token!!, "order", activeOrder!!.id).points.map { LatLng(it.latitude, it.longitude) }
            }.getOrElse { loadRiderRoadRoute(current, target) }
            incomingOrder != null && current != null && pickup != null && dropoff != null -> {
                val first = loadRiderRoadRoute(current, pickup)
                val second = loadRiderRoadRoute(pickup, dropoff)
                first + second.drop(1)
            }
            else -> emptyList()
        }
    }

    LaunchedEffect(map, current, pickup, dropoff, routePoints, activeOrder?.status, guidanceActive, guidanceStarting, locationSync.bearingDegrees, headingUpEnabled, demandHeatmapEnabled, demandPoints) {
        val googleMap = map ?: return@LaunchedEffect
        if (guidanceActive || guidanceStarting) {
            runCatching { googleMap.isMyLocationEnabled = false }
            riderLocationMarker?.remove()
            riderLocationMarker = null
            return@LaunchedEffect
        }
        googleMap.clear()
        riderLocationMarker = null
        runCatching { googleMap.isMyLocationEnabled = current != null }
        configureLightweight2DMap(googleMap)
        flattenMapCamera(googleMap)
        if(demandHeatmapEnabled)demandPoints.forEach{point->
            val center=LatLng(point.latitude,point.longitude);val strength=point.demandScore.coerceIn(1,20);val radius=85.0+strength*18.0
            googleMap.addCircle(CircleOptions().center(center).radius(radius*1.7).fillColor(android.graphics.Color.argb(22,255,193,7)).strokeColor(android.graphics.Color.TRANSPARENT).zIndex(1f))
            googleMap.addCircle(CircleOptions().center(center).radius(radius).fillColor(android.graphics.Color.argb(40,255,82,40)).strokeColor(android.graphics.Color.TRANSPARENT).zIndex(2f))
            googleMap.addCircle(CircleOptions().center(center).radius(radius*.48).fillColor(android.graphics.Color.argb(65,220,0,190)).strokeColor(android.graphics.Color.TRANSPARENT).zIndex(3f))
        }
        pickup?.let { googleMap.addMarker(MarkerOptions().position(it).title(mapOrder?.store?.name ?: "Pickup").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE))) }
        dropoff?.let { googleMap.addMarker(MarkerOptions().position(it).title("Customer").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET))) }
        if (routePoints.size > 1) googleMap.addPolyline(PolylineOptions().addAll(routePoints).color(android.graphics.Color.rgb(66, 133, 244)).width(13f))
        if (current != null) {
            val zoom=googleMap.cameraPosition.zoom.coerceAtLeast(16f)
            val bearing=if(headingUpEnabled)locationSync.bearingDegrees?:googleMap.cameraPosition.bearing else 0f
            googleMap.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(current).zoom(zoom).bearing(bearing).tilt(0f).build()))
        }
    }

    fun navigateTo(order: RiderOrder, useWaze: Boolean) {
        val toPickup = order.status == "rider_assigned"
        val lat = if (toPickup) order.store.latitude else order.deliveryLatitude
        val lng = if (toPickup) order.store.longitude else order.deliveryLongitude
        val address = if (toPickup) order.store.address else order.deliveryAddress
        val opened = if (useWaze) openRiderWaze(context, lat, lng, address) else openRiderGoogleMaps(context, lat, lng, address)
        if (!opened) Toast.makeText(context, if (useWaze) "Waze is not installed." else "Google Maps is not installed.", Toast.LENGTH_SHORT).show()
    }

    fun stopHomeGuidance() {
        homeNavigator?.stopGuidance()
        homeNavigator?.clearDestinations()
        guidanceStarting = false
        guidanceActive = false
    }

    fun startHomeGuidance(order: RiderOrder) {
        val hostActivity = activity
        if (hostActivity == null) {
            error = "Turn-by-turn navigation is unavailable on this screen."
            return
        }
        val toPickup = order.status == "rider_assigned"
        val latitude = if (toPickup) order.store.latitude else order.deliveryLatitude
        val longitude = if (toPickup) order.store.longitude else order.deliveryLongitude
        val title = if (toPickup) "Pickup: ${order.store.name}" else "Drop-off: ${order.customer.name.ifBlank { "Customer" }}"
        if (latitude == null || longitude == null) {
            error = "Destination location is unavailable."
            return
        }

        guidanceStarting = true
        routePoints = emptyList()
        map?.clear()
        riderLocationMarker = null
        error = null
        scope.launch {
        val sharedRoute = runCatching { RiderApiClient.loadSyncedLiveRoute(session.token!!, "order", order.id) }.getOrNull()
        NavigationApi.getNavigator(hostActivity, object : NavigationApi.NavigatorListener {
            override fun onNavigatorReady(navigator: Navigator) {
                homeNavigator = navigator
                navigator.setTaskRemovedBehavior(Navigator.TaskRemovedBehavior.QUIT_SERVICE)
                navigationView.getMapAsync { ready ->
                    map = ready
                    ready.clear()
                    ready.uiSettings.isMapToolbarEnabled = false
                    ready.uiSettings.isCompassEnabled = false
                    configureLightweight2DMap(ready)
                    ready.followMyLocation(GoogleMap.CameraPerspective.TILTED)
                    runCatching { ready.isMyLocationEnabled = false }
                    riderLocationMarker?.remove()
                    riderLocationMarker = null
                }
                val waypoint = Waypoint.builder()
                    .setLatLng(latitude, longitude)
                    .setTitle(title)
                    .setVehicleStopover(true)
                    .build()
                val routeRequest = if (!sharedRoute?.routeToken.isNullOrBlank()) {
                    val custom = CustomRoutesOptions.builder()
                        .setRouteToken(sharedRoute!!.routeToken!!)
                        .setTravelMode(CustomRoutesOptions.TravelMode.TWO_WHEELER)
                        .build()
                    navigator.setDestinations(listOf(waypoint), custom)
                } else {
                    val routing = RoutingOptions().apply { travelMode(RoutingOptions.TravelMode.TWO_WHEELER) }
                    navigator.setDestination(waypoint, routing)
                }
                routeRequest.setOnResultListener { routeStatus ->
                    if (routeStatus == Navigator.RouteStatus.OK) {
                        navigator.setAudioGuidance(Navigator.AudioGuidance.VOICE_ALERTS_AND_GUIDANCE)
                        navigator.startGuidance()
                        guidanceActive = true
                        guidanceStarting = false
                        sheetExpanded = false
                    } else {
                        guidanceStarting = false
                        error = "Unable to start navigation: ${routeStatus.name.replace('_', ' ').lowercase()}."
                    }
                }
            }

            override fun onError(errorCode: Int) {
                guidanceStarting = false
                error = when (errorCode) {
                    NavigationApi.ErrorCode.NOT_AUTHORIZED -> "Navigation API key is not authorized for this Rider app."
                    NavigationApi.ErrorCode.TERMS_NOT_ACCEPTED -> "Accept Google Navigation terms to continue."
                    NavigationApi.ErrorCode.NETWORK_ERROR -> "Navigation needs an internet connection."
                    NavigationApi.ErrorCode.LOCATION_PERMISSION_MISSING -> "Location permission is required."
                    else -> "Navigation could not start (error $errorCode)."
                }
            }
        })
        }
    }

    fun openDefaultNavigation(order: RiderOrder) {
        when (defaultNavigation) {
            "waze" -> navigateTo(order, true)
            "google" -> navigateTo(order, false)
            else -> startHomeGuidance(order)
        }
    }

    fun goOnlineAfterIdentityVerification() {
        showIdentityVerification = false
        val point = current
        if (point == null) {
            onlineActivationError = if(dashboard?.faceRecognitionEnabled != false) "Your face was verified, but AYOO is still waiting for a fresh GPS location. Keep Location on and try again." else "AYOO is still waiting for a fresh GPS location. Keep Location on and try again."
            return
        }
        actionLoading = true
        scope.launch {
            try {
                val updated=RiderApiClient.setOnlineStatus(session.token!!, "online", point.latitude, point.longitude)
                session.updateOnlineStatus(updated)
                onlineActivationError=null
                refreshData(false)
                onRefresh()
            } catch (e: Exception) {
                val reason=e.message ?: "Unable to go online."
                error=reason
                onlineActivationError=if(dashboard?.faceRecognitionEnabled != false) "Your face was verified, but Rider is still OFFLINE. $reason" else "Rider is still OFFLINE. $reason"
            } finally {
                actionLoading = false
            }
        }
    }

    fun toggleOnlineStatus() {
        if (status == "offline") {
            if (current == null) {
                error = "Waiting for your current GPS location."
                return
            }
            if (dashboard?.faceRecognitionEnabled != false) showIdentityVerification = true
            else goOnlineAfterIdentityVerification()
            return
        }
        actionLoading = true
        scope.launch {
            try {
                session.updateOnlineStatus(RiderApiClient.setOnlineStatus(session.token!!, "offline", current?.latitude, current?.longitude))
                refreshData(false)
                onRefresh()
            } catch (e: Exception) {
                error = e.message
            } finally {
                actionLoading = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AndroidView(
            factory = {
                navigationView.apply {
                    getMapAsync { ready ->
                        map = ready
                        configureLightweight2DMap(ready)
                        ready.uiSettings.isMapToolbarEnabled = false
                        ready.uiSettings.isCompassEnabled = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if(!guidanceActive)Surface(
            modifier=Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end=10.dp,top=10.dp).size(52.dp).clickable {
                val ready=map?:return@clickable
                if(guidanceActive){
                    ready.followMyLocation(GoogleMap.CameraPerspective.TILTED)
                    runCatching{ready.isMyLocationEnabled=false}
                }else current?.let{point->
                    headingUpEnabled=true
                    ready.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(point).zoom(ready.cameraPosition.zoom.coerceAtLeast(16f)).bearing(locationSync.bearingDegrees?:ready.cameraPosition.bearing).tilt(0f).build()))
                }
            },
            shape=CircleShape,
            color=if(headingUpEnabled||guidanceActive)Color(0xFF1A73E8) else Color(0xFF101318),
            shadowElevation=7.dp
        ){
            Box(contentAlignment=Alignment.Center){
                Icon(painterResource(R.drawable.ayoo_navigation_icon),"Face travel direction",tint=Color.White,modifier=Modifier.size(25.dp))
                Text("N",modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=2.dp),color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Black)
            }
        }

        if(!guidanceActive)Column(
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 8.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                modifier = Modifier.size(36.dp).clickable(onClick = onOpenNotifications),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_push_notification),
                        contentDescription = "Open Rider notifications",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            RiderMapControl(label = "+") { map?.animateCamera(CameraUpdateFactory.zoomIn()) }
            RiderMapControl(label = "−") { map?.animateCamera(CameraUpdateFactory.zoomOut()) }
            RiderMapControl(label = "H",active=demandHeatmapEnabled){
                demandHeatmapEnabled=!demandHeatmapEnabled
                if(demandHeatmapEnabled)scope.launch{runCatching{RiderApiClient.loadDemandHeatmap(session.token!!)}.onSuccess{demandPoints=it}.onFailure{error=it.message?:"Unable to load booking heatmap."}}
                else demandPoints=emptyList()
            }
            Surface(
                modifier = Modifier.size(36.dp).clickable {
                    current?.let { point ->
                        val ready = map ?: return@let
                        if (guidanceActive) {
                            ready.followMyLocation(GoogleMap.CameraPerspective.TILTED)
                            runCatching { ready.isMyLocationEnabled = false }
                        }
                        else {
                            headingUpEnabled=true
                            ready.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(point).zoom(ready.cameraPosition.zoom.coerceAtLeast(16f)).bearing(locationSync.bearingDegrees?:ready.cameraPosition.bearing).tilt(0f).build()))
                        }
                    }
                },
                shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ayoo_navigation_icon),
                        contentDescription = "Recenter rider",
                        tint = Color(0xFF1A73E8),
                        modifier = Modifier.size(19.dp).rotate(if (guidanceActive) 0f else ((locationSync.bearingDegrees ?: 0f) - (map?.cameraPosition?.bearing ?: 0f)))
                    )
                }
            }
        }

        queuedDispatchBooking?.takeIf{!guidanceActive}?.let { queued ->
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(14.dp).fillMaxWidth(),
                shape = RoundedCornerShape(16.dp), color = RiderPurple, shadowElevation = 8.dp
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("NEXT DELIVERY · ${queued.serviceLabel.uppercase()}", color = MaterialTheme.colorScheme.onSecondary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text(queued.pickupName, color = MaterialTheme.colorScheme.onSecondary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("${queued.referenceNo} · Queued until the current delivery is completed", color = MaterialTheme.colorScheme.onSecondary.copy(alpha=.86f), fontSize = 12.sp)
                }
            }
        }

        val sheetHeight by animateDpAsState(
            if(guidanceActive)0.dp else if (sheetExpanded) if (sharedTrip != null) 455.dp else if (activeOrder != null) 265.dp else 250.dp else 88.dp,
            label = "rider-sheet"
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(sheetHeight)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { sheetDragDistance = 0f },
                        onVerticalDrag = { _, drag -> sheetDragDistance += drag },
                        onDragEnd = {
                            if (sheetDragDistance > 40f) sheetExpanded = false
                            if (sheetDragDistance < -40f) sheetExpanded = true
                            sheetDragDistance = 0f
                        }
                    )
                },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface, shadowElevation = 14.dp
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                Box(Modifier.fillMaxWidth().height(28.dp).clickable { sheetExpanded = !sheetExpanded }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 45.dp, height = 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
                }
                if (activeOrder == null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isOnline) "You're online" else "You're offline", Modifier.weight(1f), fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Surface(
                            modifier = Modifier.size(40.dp).clickable(enabled = !actionLoading) { toggleOnlineStatus() },
                            shape = CircleShape,
                            color = if (isOnline) RiderSuccessFilled else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                RiderPowerIcon(if (isOnline) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (!sheetExpanded) {
                    if (activeOrder == null) Text(if (isOnline) "Watching for ready pickup jobs" else "Tap power to go online", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    return@Surface
                }
                sharedTrip?.let { RiderSharedTripOverview(it, sharedOrders, compact = true) }
                Spacer(Modifier.height(if (activeOrder != null) 2.dp else 8.dp))
                when {
                    loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = RiderPinkDeep) }
                    activeOrder != null -> ActiveFoodDeliveryPanel(
                        order = activeOrder!!,
                        loading = actionLoading,
                        navigationActive = guidanceActive,
                        navigationStarting = guidanceStarting,
                        onChooseNavigation = { activeOrder?.let(::openDefaultNavigation) },
                        onEndNavigation = { stopHomeGuidance() },
                        onCancel = { showCancelDialog = true },
                        onAction = {
                            val order = activeOrder ?: return@ActiveFoodDeliveryPanel
                            if(order.fulfillmentMode=="smart_pabili" && order.status in setOf("rider_assigned","picked_up","on_the_way")) { showShopping=true;return@ActiveFoodDeliveryPanel }
                            actionLoading = true
                            scope.launch {
                                try {
                                    stopHomeGuidance()
                                    when (order.status) {
                                        "rider_assigned" -> RiderApiClient.updateOrderStatus(session.token!!, order.id, "picked_up")
                                        "picked_up" -> RiderApiClient.updateOrderStatus(session.token!!, order.id, "delivered")
                                        "on_the_way" -> RiderApiClient.updateOrderStatus(session.token!!, order.id, "delivered")
                                    }
                                    refreshData(false); onRefresh()
                                } catch (e: Exception) {
                                    if (e.message?.contains("HANDED TO RIDER", ignoreCase = true) == true || e.message?.contains("handover", ignoreCase = true) == true) {
                                        handoverWaitingOrderId = order.id
                                        error = null
                                    } else if (e.message?.contains("20 meters", ignoreCase = true) == true || e.message?.contains("delivery location", ignoreCase = true) == true) {
                                        deliveryLocationError = e.message ?: "You are not at the delivery location yet."
                                        error = null
                                    } else error = e.message
                                } finally { actionLoading = false }
                            }
                        }
                    )
                    else -> {
                        Text(if (isOnline) "Ready-for-pickup jobs" else "Ready when you are", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            if (!isOnline) "Go online to receive jobs near your current location."
                            else if (availableOrders.isEmpty()) availabilityMessage ?: "Waiting for eligible Ready for pickup orders near you."
                            else "Nearby Ready for pickup orders are available.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RiderMetric("Ready jobs", availableOrders.size.toString(), Modifier.weight(1f))
                            RiderMetric("Today", dashboard?.stats?.todayDeliveries?.toString() ?: "0", Modifier.weight(1f))
                            RiderMetric("Earnings", pesoMap(dashboard?.stats?.todayEarnings ?: 0.0), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onOpenJobs, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("View all ready-for-pickup jobs", color = MaterialTheme.colorScheme.secondary, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        if(guidanceActive)Surface(
            modifier=Modifier.align(Alignment.BottomEnd).padding(18.dp).size(52.dp).clickable{stopHomeGuidance()},
            shape=CircleShape,color=Color(0xFFC83E4D),shadowElevation=8.dp
        ){Box(contentAlignment=Alignment.Center){Text("×",color=Color.White,fontSize=34.sp,fontWeight=FontWeight.Light)}}
    }

    dispatchOffer?.takeIf { isOnline }?.let { offer ->
        var seconds by remember(offer.id) { mutableStateOf(offer.secondsRemaining) }
        LaunchedEffect(offer.id) { while(seconds>0){delay(1_000);seconds--};if(seconds<=0){dispatchOffer=null;refreshData(false)} }
        RiderDispatchOfferPreview(
            offer = offer,
            current = current,
            seconds = seconds,
            loading = actionLoading,
            onIgnore = { actionLoading=true;scope.launch{try{RiderApiClient.declineDispatchOffer(session.token!!,offer.id);ignoredHomeBookings=ignoredHomeBookings+"${offer.booking.service}:${offer.booking.id}";dispatchOffer=null;refreshData(false)}catch(e:Exception){error=e.message}finally{actionLoading=false}} },
            onAccept = { actionLoading=true;scope.launch{try{RiderApiClient.acceptDispatchOffer(session.token!!,offer.id);dispatchOffer=null;refreshData(false);sheetExpanded=true;onRefresh()}catch(e:Exception){error=e.message}finally{actionLoading=false}} }
        )
    }

    if (handoverWaitingOrderId != null && activeOrder?.id == handoverWaitingOrderId) {
        val orderReference = activeOrder!!.orderNo.ayooOrderReference()
        AlertDialog(
            onDismissRequest = {},
            title = { Text("HANDED TO RIDER $orderReference", textAlign = TextAlign.Center) },
            text = { Text("The vendor has not tapped HANDED TO RIDER yet. Ask the vendor to confirm the handover, then tap PICKUP $orderReference again.", textAlign = TextAlign.Center) },
            confirmButton = {
                Button(
                    onClick = {
                        val waitingOrder = activeOrder ?: return@Button
                        actionLoading = true
                        scope.launch {
                            try {
                                RiderApiClient.updateOrderStatus(session.token!!, waitingOrder.id, "picked_up")
                                handoverWaitingOrderId = null
                                error = null
                                refreshData(false)
                                onRefresh()
                            } catch (e: Exception) {
                                refreshData(false)
                                if (activeOrder?.status == "rider_assigned") error = e.message
                                else handoverWaitingOrderId = null
                            } finally { actionLoading = false }
                        }
                    },
                    enabled = !actionLoading
                ) { Text(if (actionLoading) "Checking…" else "Check status") }
            }
        )
    }

    deliveryLocationError?.let { message ->
        AlertDialog(
            onDismissRequest = { deliveryLocationError = null },
            title = { Text("Delivery location required") },
            text = { Text(message) },
            confirmButton = { Button(onClick = { deliveryLocationError = null }) { Text("OK") } }
        )
    }

    if (showCancelDialog && activeOrder?.status == "rider_assigned") {
        val order = activeOrder!!
        RiderMapCancelDialog(
            loading = actionLoading,
            onDismiss = { if (!actionLoading) showCancelDialog = false },
            onConfirm = { reason ->
                actionLoading = true
                scope.launch {
                    try {
                        stopHomeGuidance()
                        RiderApiClient.cancelAssignedOrder(session.token!!, order.id, reason)
                        ignoredOrderIds = ignoredOrderIds + order.id
                        showCancelDialog = false
                        refreshData(false)
                        onRefresh()
                    } catch (e: Exception) {
                        error = e.message ?: "Unable to cancel this delivery."
                    } finally {
                        actionLoading = false
                    }
                }
            }
        )
    }

    if (isOnline && (!locationSync.permissionGranted || !locationSync.gpsEnabled)) {
        val missingPermission = !locationSync.permissionGranted
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (missingPermission) "Location permission required" else "Turn on GPS") },
            text = { Text("AYOO Rider needs your live location for nearby bookings and delivery navigation.") },
            confirmButton = {
                Button(onClick = {
                    val intent = if (missingPermission) Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")) else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    runCatching { context.startActivity(intent) }
                }, colors = ButtonDefaults.buttonColors(containerColor = RiderPinkDeep)) { Text("Open settings") }
            }
        )
    }

    if (showIdentityVerification) {
        RiderIdentityVerificationDialog(
            token = session.token!!,
            onDismiss = { showIdentityVerification = false },
            onVerified = ::goOnlineAfterIdentityVerification
        )
    }
    onlineActivationError?.let { message ->
        AlertDialog(
            onDismissRequest = { onlineActivationError = null },
            title = { Text("Rider is still OFFLINE") },
            text = { Text(message) },
            confirmButton = {
                Button(onClick = { onlineActivationError = null;goOnlineAfterIdentityVerification() }) {
                    Text("Retry Go Online")
                }
            },
            dismissButton = { TextButton(onClick = { onlineActivationError = null }) { Text("Close") } }
        )
    }
}

private fun configureLightweight2DMap(map:GoogleMap) {
    map.mapType=GoogleMap.MAP_TYPE_NORMAL
    map.isBuildingsEnabled=false
    map.isIndoorEnabled=false
    map.isTrafficEnabled=false
    map.uiSettings.isTiltGesturesEnabled=false
    map.uiSettings.isRotateGesturesEnabled=false
    map.uiSettings.isCompassEnabled=false
    map.uiSettings.isIndoorLevelPickerEnabled=false
    map.uiSettings.isMapToolbarEnabled=false
}

private fun flattenMapCamera(map:GoogleMap) {
    val current=map.cameraPosition
    if(current.tilt!=0f)map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(current).tilt(0f).build()))
}

@Composable
private fun RiderPowerIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 2.7.dp.toPx()
        drawArc(
            color = color,
            startAngle = -42f,
            sweepAngle = 264f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(stroke, stroke),
            size = androidx.compose.ui.geometry.Size(size.width - stroke * 2, size.height - stroke * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width / 2f, 0f),
            end = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * .48f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun RiderMapControl(
    label: String,
    active: Boolean = false,
    wide: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .then(if (wide) Modifier.width(70.dp) else Modifier.size(36.dp))
            .height(36.dp)
            .clickable(onClick = onClick),
        shape = if (wide) RoundedCornerShape(16.dp) else CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Black,
                fontSize = if (wide) 11.sp else 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun ActiveFoodDeliveryPanel(
    order: RiderOrder,
    loading: Boolean,
    navigationActive: Boolean,
    navigationStarting: Boolean,
    onChooseNavigation: () -> Unit,
    onEndNavigation: () -> Unit,
    onCancel: () -> Unit,
    onAction: () -> Unit
) {
    val goingToPickup = order.status == "rider_assigned"
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (goingToPickup) "Go to pickup" else "Deliver to customer", color = RiderPinkDeep, fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(pesoMap(order.riderEarning), color = RiderPinkDeep, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        RiderActiveRouteRow(
            color = RiderPinkDeep,
            label = "Pickup",
            title = order.store.name,
            address = order.store.address,
            distance = "${formatRouteKm(order.riderToStoreKm)} from you"
        )
        RiderActiveRouteRow(
            color = RiderPurple,
            label = "Drop-off",
            title = order.customer.name.ifBlank { "Customer" },
            address = order.deliveryAddress,
            distance = "${formatRouteKm(order.storeToCustomerKm)} from pickup"
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            RiderCircleAction(
                onClick = if (navigationActive) onEndNavigation else onChooseNavigation,
                enabled = !navigationStarting
            ) {
                if (navigationStarting) {
                    Text("…", color = RiderPinkDeep, fontWeight = FontWeight.Black, fontSize = 18.sp)
                } else if (navigationActive) {
                    Text("■", color = RiderPinkDeep, fontWeight = FontWeight.Black, fontSize = 15.sp)
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ayoo_navigation_icon),
                        contentDescription = "Navigate",
                        modifier = Modifier.size(27.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Button(
                onClick = onAction,
                enabled = !loading,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RiderPinkDeep)
            ) {
                Text(
                    if (loading) "Updating…" else when (order.status) {
                        "rider_assigned" -> if(order.fulfillmentMode=="smart_pabili") "SHOP & DELIVER" else "PICKUP ${order.orderNo.ayooOrderReference()}"
                        "picked_up" -> if(order.fulfillmentMode=="smart_pabili") "DELIVERY PROOF" else "Delivered"
                        "on_the_way" -> if(order.fulfillmentMode=="smart_pabili") "DELIVERY PROOF" else "Delivered"
                        else -> "Update"
                    }, fontWeight = FontWeight.Black
                )
            }
            if (order.status == "rider_assigned") {
                Surface(
                    modifier = Modifier.size(46.dp).clip(CircleShape).clickable(enabled = !loading, onClick = onCancel),
                    color = MaterialTheme.colorScheme.error,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ayoo_close),
                            contentDescription = "Cancel delivery",
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderCircleAction(
    onClick: () -> Unit,
    enabled: Boolean,
    background: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.size(46.dp).clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = if (enabled) background else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun RiderActiveRouteRow(color: Color, label: String, title: String, address: String, distance: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp).size(13.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = color, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text(distance, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RiderDispatchOfferPreview(
    offer: RiderDispatchOffer,
    current: LatLng?,
    seconds: Int,
    loading: Boolean,
    onIgnore: () -> Unit,
    onAccept: () -> Unit
) {
    val context = LocalContext.current
    val booking = offer.booking
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val mapBottomPadding = with(density) { 275.dp.roundToPx() }
    val mapView = remember(offer.id) { MapView(context).apply { onCreate(Bundle()); onResume() } }
    var offerMap by remember(offer.id) { mutableStateOf<GoogleMap?>(null) }
    var route by remember(offer.id, current) { mutableStateOf<List<LatLng>>(emptyList()) }
    val pickup = if (booking.pickupLatitude != null && booking.pickupLongitude != null) LatLng(booking.pickupLatitude, booking.pickupLongitude) else null
    val dropoff = if (booking.dropoffLatitude != null && booking.dropoffLongitude != null) LatLng(booking.dropoffLatitude, booking.dropoffLongitude) else null

    DisposableEffect(mapView) { onDispose { mapView.onPause(); mapView.onDestroy() } }
    LaunchedEffect(offer.id, current, pickup, dropoff) {
        // Never draw a direct point-to-point fallback: it looks like an
        // off-road/air route. Keep the markers visible while road geometry loads.
        route = emptyList()
        route = when {
            current != null && pickup != null && dropoff != null -> coroutineScope {
                val toPickup=async{loadRiderRoadRoute(current,pickup)}
                val toDropoff=async{loadRiderRoadRoute(pickup,dropoff)}
                val firstLeg=toPickup.await()
                val secondLeg=toDropoff.await()
                if(firstLeg.size>1&&secondLeg.size>1) firstLeg+secondLeg.drop(1) else emptyList()
            }
            pickup != null && dropoff != null -> loadRiderRoadRoute(pickup, dropoff)
            else -> emptyList()
        }
    }
    LaunchedEffect(offerMap, current, pickup, dropoff, route, darkMap) {
        val ready = offerMap ?: return@LaunchedEffect
        configureLightweight2DMap(ready)
        flattenMapCamera(ready)
        ready.setMapStyle(MapStyleOptions.loadRawResourceStyle(context, if (darkMap) R.raw.map_style_dark else R.raw.map_style_light))
        ready.clear()
        ready.setPadding(0, 0, 0, mapBottomPadding)
        runCatching { ready.isMyLocationEnabled = current != null }
        pickup?.let { ready.addMarker(MarkerOptions().position(it).title(booking.pickupName).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE))) }
        dropoff?.let { ready.addMarker(MarkerOptions().position(it).title(booking.dropoffName).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET))) }
        if(route.size>1)ready.addPolyline(PolylineOptions().addAll(route).color(android.graphics.Color.rgb(66,133,244)).width(14f))
        val points=listOfNotNull(current,pickup,dropoff)
        if(points.size>1)runCatching{ready.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.builder().apply{points.forEach(::include)}.build(),130))}
        else points.firstOrNull()?.let{ready.animateCamera(CameraUpdateFactory.newLatLngZoom(it,15f))}
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // Match the proven Jobs > Details > View map template so the action
            // row stays fully visible on short phones and above gesture controls.
            val bookingSheetBottomGap = (maxHeight * 0.12f).coerceIn(72.dp, 110.dp)
            AndroidView(
                factory = { mapView.apply { getMapAsync { ready -> offerMap=ready;ready.uiSettings.isMapToolbarEnabled=false;ready.uiSettings.isCompassEnabled=false;ready.uiSettings.isZoomControlsEnabled=false } } },
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                modifier=Modifier.fillMaxWidth().padding(14.dp),
                color=AyooTheme.colors.surfaceElevated.copy(alpha=.94f),shape=RoundedCornerShape(16.dp),shadowElevation=8.dp
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text(if(offer.targetState=="queued") "There's a next delivery offer" else "There's an incoming booking",color=MaterialTheme.colorScheme.onSurface,fontSize=22.sp,fontWeight=FontWeight.Black)
                    Text("Review the full route before accepting",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
                }
            }
            Surface(
                modifier=Modifier.align(Alignment.BottomCenter).padding(start=7.dp,end=7.dp,bottom=bookingSheetBottomGap).fillMaxWidth(),
                shape=RoundedCornerShape(20.dp),
                color=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface,shadowElevation=18.dp
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=9.dp),
                    verticalArrangement=Arrangement.spacedBy(4.dp)
                ) {
                    offer.sharedTripSummary?.let { Text(it, color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis) }
                    Text("${booking.serviceLabel} • ${formatRouteKm(booking.totalRouteKm)} total",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    RiderCompactRouteRow(RiderPinkDeep,booking.pickupName,booking.pickupAddress,formatRouteKm(booking.riderToPickupKm))
                    RiderCompactRouteRow(RiderPurple,booking.dropoffName.ifBlank{"Customer"},booking.dropoffAddress,formatRouteKm(booking.pickupToDropoffKm))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Text("You earn",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=14.sp)
                        Text(pesoMap(booking.riderEarning),color=RiderPinkDeep,fontWeight=FontWeight.Black,fontSize=18.sp)
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick=onIgnore,enabled=!loading,modifier=Modifier.weight(1f).height(42.dp),shape=RoundedCornerShape(11.dp)){Text("Ignore",fontSize=14.sp,fontWeight=FontWeight.Bold)}
                        Button(onClick=onAccept,enabled=!loading&&seconds>0,modifier=Modifier.weight(1f).height(42.dp),shape=RoundedCornerShape(11.dp),colors=ButtonDefaults.buttonColors(containerColor=RiderPinkDeep)){
                            Text(if(loading)"Accepting…" else "Accept • ${seconds}s",fontWeight=FontWeight.Black,fontSize=14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderMapCancelDialog(
    loading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val reasons = listOf(
        "Vehicle problem",
        "Personal emergency",
        "Pickup location is inaccessible",
        "Store delay is too long"
    )
    var selected by remember { mutableStateOf(reasons.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Release booking?", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("The booking will search for another rider. Reserved COD allocation is released. After store purchase or payment starts, contact AYOO for review.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { selected = reason }.padding(vertical = 7.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == reason,
                            onClick = { selected = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = AyooTheme.colors.switchChecked)
                        )
                        Text(reason, modifier = Modifier.padding(start = 5.dp), fontWeight = if (selected == reason) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                enabled = !loading,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
            ) { Text(if (loading) "Releasing…" else "Release booking") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Keep delivery") } }
    )
}

@Composable
private fun RiderRouteRow(color: Color, title: String, address: String, distance: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(13.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(horizontal = 10.dp).weight(1f)) {
            Text(title, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(distance, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable
private fun RiderMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RiderJobMapPreview(
    order: RiderOrder,
    current: LatLng?,
    loading: Boolean,
    title: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onAccept: () -> Unit
) {
    val context = LocalContext.current
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val mapBottomPadding = with(density) { 275.dp.roundToPx() }
    val mapView = remember(order.id) { MapView(context).apply { onCreate(Bundle()); onResume() } }
    var map by remember(order.id) { mutableStateOf<GoogleMap?>(null) }
    var route by remember(order.id, current) { mutableStateOf<List<LatLng>>(emptyList()) }
    val pickup = if (order.store.latitude != null && order.store.longitude != null) LatLng(order.store.latitude, order.store.longitude) else null
    val dropoff = if (order.deliveryLatitude != null && order.deliveryLongitude != null) LatLng(order.deliveryLatitude, order.deliveryLongitude) else null

    DisposableEffect(mapView) { onDispose { mapView.onPause(); mapView.onDestroy() } }
    LaunchedEffect(order.id, current, pickup, dropoff) {
        route = emptyList()
        route = when {
            current != null && pickup != null && dropoff != null -> coroutineScope {
                val toPickup=async{loadRiderRoadRoute(current,pickup)}
                val toDropoff=async{loadRiderRoadRoute(pickup,dropoff)}
                val firstLeg=toPickup.await()
                val secondLeg=toDropoff.await()
                if(firstLeg.size>1&&secondLeg.size>1) firstLeg+secondLeg.drop(1) else emptyList()
            }
            pickup != null && dropoff != null -> loadRiderRoadRoute(pickup, dropoff)
            else -> emptyList()
        }
    }
    LaunchedEffect(map, current, pickup, dropoff, route) {
        val ready = map ?: return@LaunchedEffect
        configureLightweight2DMap(ready)
        flattenMapCamera(ready)
        ready.setMapStyle(MapStyleOptions.loadRawResourceStyle(context, if (darkMap) R.raw.map_style_dark else R.raw.map_style_light))
        ready.clear()
        ready.setPadding(0, 0, 0, mapBottomPadding)
        runCatching { ready.isMyLocationEnabled = current != null }
        pickup?.let { ready.addMarker(MarkerOptions().position(it).title(order.store.name).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE))) }
        dropoff?.let { ready.addMarker(MarkerOptions().position(it).title("Drop-off").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET))) }
        if (route.size > 1) ready.addPolyline(PolylineOptions().addAll(route).color(android.graphics.Color.rgb(66, 133, 244)).width(14f))
        val points = listOfNotNull(current, pickup, dropoff)
        if (points.size > 1) runCatching { ready.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.builder().apply { points.forEach(::include) }.build(), 150)) }
        else points.firstOrNull()?.let { ready.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 15f)) }
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val bookingSheetBottomGap = (maxHeight * 0.12f).coerceIn(72.dp, 110.dp)
            AndroidView(factory = { mapView.apply { getMapAsync { ready -> map = ready; ready.uiSettings.isMapToolbarEnabled = false; ready.uiSettings.isCompassEnabled = false } } }, modifier = Modifier.fillMaxSize())
            Surface(modifier = Modifier.fillMaxWidth().padding(14.dp), color = AyooTheme.colors.surfaceElevated.copy(alpha = .94f), shape = RoundedCornerShape(16.dp), shadowElevation = 8.dp) {
                Column(Modifier.padding(15.dp)) {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Review the full route before accepting", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            Surface(modifier = Modifier.align(Alignment.BottomCenter).padding(start = 7.dp, end = 7.dp, bottom = bookingSheetBottomGap).fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 18.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Food delivery • ${formatRouteKm(order.totalRouteKm)} total", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    RiderCompactRouteRow(RiderPinkDeep, order.store.name, order.store.address, formatRouteKm(order.riderToStoreKm))
                    RiderCompactRouteRow(RiderPurple, order.customer.name.ifBlank { "Customer" }, order.deliveryAddress, formatRouteKm(order.storeToCustomerKm))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if(order.statusLabel.startsWith("Additional delivery")) Text(order.statusLabel, color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, fontSize=12.sp)
                        Text("You earn", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Text(pesoMap(order.riderEarning), color = RiderPinkDeep, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = !loading, modifier = Modifier.weight(1f).height(42.dp), shape = RoundedCornerShape(11.dp)) { Text(dismissLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        Button(onClick = onAccept, enabled = !loading && order.canAccept, modifier = Modifier.weight(1f).height(42.dp), shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = RiderPinkDeep)) { Text(if (loading) "Accepting…" else "Accept", fontSize = 14.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderCompactRouteRow(color: Color, title: String, address: String, distance: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(horizontal = 8.dp).weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(distance, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

private suspend fun loadRiderRoadRoute(start: LatLng, end: LatLng): List<LatLng> = withContext(Dispatchers.IO) {
    runCatching {
        val url = URL("https://router.project-osrm.org/route/v1/driving/${start.longitude},${start.latitude};${end.longitude},${end.latitude}?overview=full&geometries=geojson&steps=true")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 8_000; readTimeout = 12_000
            setRequestProperty("Accept", "application/json"); setRequestProperty("User-Agent", "AYOO-Rider/1.0")
        }
        val status = connection.responseCode
        val text = (if (status in 200..299) connection.inputStream else connection.errorStream)?.let { BufferedReader(InputStreamReader(it)).use(BufferedReader::readText) }.orEmpty()
        connection.disconnect()
        val coordinates = JSONObject(text).getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
        buildList { for (i in 0 until coordinates.length()) coordinates.getJSONArray(i).let { add(LatLng(it.getDouble(1), it.getDouble(0))) } }
    }.getOrElse { emptyList() }
}

private fun openRiderGoogleMaps(context: Context, latitude: Double?, longitude: Double?, address: String): Boolean {
    val destination = if (latitude != null && longitude != null) "$latitude,$longitude" else Uri.encode(address)
    val native=runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$destination&mode=d")).setPackage("com.google.android.apps.maps"));true }.getOrDefault(false)
    if(native)return true
    val web=if(latitude!=null&&longitude!=null)Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=driving") else Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(address)}&travelmode=driving")
    return runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,web));true}.getOrDefault(false)
}

private fun openRiderWaze(context: Context, latitude: Double?, longitude: Double?, address: String): Boolean {
    val uri = if (latitude != null && longitude != null) Uri.parse("https://waze.com/ul?ll=$latitude,$longitude&navigate=yes") else Uri.parse("https://waze.com/ul?q=${Uri.encode(address)}&navigate=yes")
    val native=runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.waze")); true }.getOrDefault(false)
    return native||runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,uri));true}.getOrDefault(false)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatRouteKm(value: Double?): String = value?.let { String.format(Locale.US, "%.1f km", it) } ?: "— km"
private fun pesoMap(value: Double): String = "₱" + String.format(Locale.US, "%,.2f", value)
