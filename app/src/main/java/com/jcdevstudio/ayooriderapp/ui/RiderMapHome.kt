package com.jcdevstudio.ayooriderapp.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.annotation.DrawableRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.RenderingEngine
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolygonOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMapOptions

import com.jcdevstudio.ayooriderapp.core.location.RiderLocationSyncState
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.network.RiderDispatchBooking
import com.jcdevstudio.ayooriderapp.core.network.RiderDispatchOffer
import com.jcdevstudio.ayooriderapp.core.network.RiderDemandPoint
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import com.jcdevstudio.ayooriderapp.model.RiderDashboard
import com.jcdevstudio.ayooriderapp.model.RiderOrder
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
    bookingsPaused: Boolean
) {
    val context = LocalContext.current
    val navigateAddress = rememberRiderAddressNavigation()
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    // MapLibre Native renderer + keyless OpenFreeMap basemap (no Google Maps billing).
    val homeMapView = remember { createRiderFreeMapView(context) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var homeStyleLoaded by remember { mutableStateOf(false) }
    var fallbackStyleAttempted by remember { mutableStateOf(false) }
    var riderLocationMarker by remember { mutableStateOf<Marker?>(null) }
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
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    var showShopping by remember { mutableStateOf(false) }
    if (showShopping) activeOrder?.let { order ->
        RiderShoppingDialog(session.token.orEmpty(), order.id, order) { showShopping = false }
    }
    var showCancelDialog by remember { mutableStateOf(false) }
    var releaseError by remember { mutableStateOf<String?>(null) }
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

    RiderFreeMapLifecycle(homeMapView)
    DisposableEffect(homeMapView, map, darkMode) {
        // A temporary dark-style failure should not leave the whole rider map blank.
        val onFailure = MapView.OnDidFailLoadingMapListener { message ->
            Log.w("AYOO-RiderMap", "MapLibre style/tiles failed: $message")
            val ready = map
            if (darkMode && ready != null && !fallbackStyleAttempted) {
                fallbackStyleAttempted = true
                homeStyleLoaded = false
                ready.setStyle("https://tiles.openfreemap.org/styles/fiord") {
                    homeStyleLoaded = true
                }
            }
        }
        homeMapView.addOnDidFailLoadingMapListener(onFailure)
        onDispose { homeMapView.removeOnDidFailLoadingMapListener(onFailure) }
    }

    val status = dashboard?.rider?.onlineStatus ?: session.rider()?.onlineStatus ?: "offline"
    val isOnline = status == "online" || status == "busy"
    val current = if (locationSync.latitude != null && locationSync.longitude != null) LatLng(locationSync.latitude, locationSync.longitude) else null
    val mapOrder = activeOrder ?: incomingOrder
    val pickup = mapOrder?.store?.let { store -> if (store.latitude != null && store.longitude != null) LatLng(store.latitude, store.longitude) else null }
    val dropoff = mapOrder?.let { order -> if (order.deliveryLatitude != null && order.deliveryLongitude != null) LatLng(order.deliveryLatitude, order.deliveryLongitude) else null }
    // During an active job the next stop, not the rider GPS, is the default focus.
    // The rider can still explicitly tap the blue recenter button to follow GPS.
    val target = activeOrder?.let { order -> if (order.status == "rider_assigned") pickup else dropoff }
    LaunchedEffect(activeOrder?.id, activeOrder?.status) { headingUpEnabled = false }
    val mapFocus = if (headingUpEnabled || target == null) current else target
    val density = LocalDensity.current
    val mapTopPaddingPx = with(density) { 16.dp.roundToPx() }
    val mapBottomGapPx = with(density) { 12.dp.roundToPx() }
    val minimumMapViewHeightPx = with(density) { 110.dp.roundToPx() }

    LaunchedEffect(map, darkMode) {
        fallbackStyleAttempted = false
        homeStyleLoaded = false
        map?.let { ready ->
            configureLightweight2DMap(ready)
            ready.setStyle(riderFreeMapStyle(darkMode)) {
                homeStyleLoaded = true
                flattenMapCamera(ready)
            }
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

    // Update markers and road geometry independently of the camera.
    // GPS/route refreshes must not pull the map away from the pickup or customer.
    LaunchedEffect(map, homeStyleLoaded, current, pickup, dropoff, routePoints, activeOrder?.status,
        guidanceActive, guidanceStarting, demandHeatmapEnabled, demandPoints) {
        val ready = map ?: return@LaunchedEffect
        if (!homeStyleLoaded) return@LaunchedEffect
        if (guidanceActive || guidanceStarting) {
            riderLocationMarker?.let { ready.removeMarker(it) }
            riderLocationMarker = null
            return@LaunchedEffect
        }
        ready.clear()
        riderLocationMarker = null
        configureLightweight2DMap(ready)
        if (demandHeatmapEnabled) demandPoints.forEach { point ->
            val center = LatLng(point.latitude, point.longitude)
            val strength = point.demandScore.coerceIn(1, 20)
            val radius = 85.0 + strength * 18.0
            drawRiderHeatCircle(ready, center, radius * 1.7, android.graphics.Color.argb(22, 255, 193, 7))
            drawRiderHeatCircle(ready, center, radius, android.graphics.Color.argb(40, 255, 82, 40))
            drawRiderHeatCircle(ready, center, radius * .48, android.graphics.Color.argb(65, 220, 0, 190))
        }
        pickup?.let { addRiderMapDot(ready, context, it, mapOrder?.store?.name ?: "Pickup", android.graphics.Color.rgb(229, 32, 143)) }
        dropoff?.let { addRiderMapDot(ready, context, it, "Customer", android.graphics.Color.rgb(123, 80, 220)) }
        if (routePoints.size > 1) ready.addPolyline(PolylineOptions().addAll(routePoints).color(android.graphics.Color.rgb(66, 133, 244)).width(13f))
        current?.let {
            riderLocationMarker = addRiderMapDot(ready, context, it, "My location", android.graphics.Color.rgb(26, 115, 232))
        }
    }

    // Place the next-stop pin in the center of the VISIBLE map area (above the sheet).
    // This reacts to drawer expansion and destination changes, not every route redraw.
    LaunchedEffect(map, homeStyleLoaded, mapFocus, sheetHeightPx, sheetExpanded, headingUpEnabled,
        if (headingUpEnabled) locationSync.bearingDegrees else null) {
        val ready = map ?: return@LaunchedEffect
        val focus = mapFocus ?: return@LaunchedEffect
        if (!homeStyleLoaded || guidanceActive || guidanceStarting) return@LaunchedEffect
        val bottomPadding = (sheetHeightPx + mapBottomGapPx)
            .coerceAtMost((homeMapView.height - minimumMapViewHeightPx).coerceAtLeast(0))
        ready.setPadding(0, mapTopPaddingPx, 0, bottomPadding)
        val bearing = if (headingUpEnabled) locationSync.bearingDegrees?.toDouble() ?: 0.0 else 0.0
        val zoom = ready.cameraPosition.zoom.coerceAtLeast(15.5)
        ready.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder().target(focus).zoom(zoom).bearing(bearing).tilt(0.0).build()
            )
        )
    }

    // All navigation leaves AYOO Rider and opens an external map application.
    fun openDefaultNavigation(order: RiderOrder) {
        val pickupTarget = order.status == "rider_assigned"
        val lat = if (pickupTarget) order.store.latitude else order.deliveryLatitude
        val lng = if (pickupTarget) order.store.longitude else order.deliveryLongitude
        val address = if (pickupTarget) order.store.address else order.deliveryAddress
        navigateAddress(if (pickupTarget) "Navigate to pickup" else "Navigate to customer", address, lat, lng)
    }
    fun stopHomeGuidance() {
        guidanceStarting=false
        guidanceActive=false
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

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val activeDetailsMaxHeight = (maxHeight * 0.36f).coerceIn(125.dp, 240.dp)
        AndroidView(
            factory = {
                homeMapView.apply {
                    getMapAsync { ready ->
                        map = ready
                        configureLightweight2DMap(ready)
                        ready.uiSettings.isAttributionEnabled = true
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
                    // Camera follows the existing rider GPS state.
                    // Current rider position is shown as a blue marker.
                }else current?.let{point->
                    headingUpEnabled=true
                    ready.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(point).zoom(ready.cameraPosition.zoom.coerceAtLeast(16.0)).bearing(locationSync.bearingDegrees?.toDouble() ?: ready.cameraPosition.bearing).tilt(0.0).build()))
                }
            },
            shape=CircleShape,
            color=if(headingUpEnabled||guidanceActive)AyooTheme.colors.infoSurface else MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ){
            Box(contentAlignment=Alignment.Center){
                Icon(painterResource(R.drawable.ayoo_navigation_icon),"Face travel direction",tint=if(headingUpEnabled||guidanceActive) AyooTheme.colors.info else AyooTheme.colors.iconPrimary,modifier=Modifier.size(25.dp))
                Text("N",modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=2.dp),color=AyooTheme.colors.iconSecondary,fontSize=9.sp,fontWeight=FontWeight.Bold)
            }
        }

        if(!guidanceActive)Column(
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 8.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp).clickable(onClick = onOpenNotifications),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_push_notification),
                        contentDescription = "Open Rider notifications",
                        tint = AyooTheme.colors.iconPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            RiderMapControl(label = "+", description = "Zoom in") { map?.animateCamera(CameraUpdateFactory.zoomIn()) }
            RiderMapControl(label = "−", description = "Zoom out") { map?.animateCamera(CameraUpdateFactory.zoomOut()) }
            RiderMapControl(iconRes = R.drawable.ic_ayoo_heatmap,
                description = if (demandHeatmapEnabled) "Hide demand heatmap" else "Show demand heatmap",
                active = demandHeatmapEnabled) {
                demandHeatmapEnabled=!demandHeatmapEnabled
                if(demandHeatmapEnabled)scope.launch{runCatching{RiderApiClient.loadDemandHeatmap(session.token!!)}.onSuccess{demandPoints=it}.onFailure{error=it.message?:"Unable to load booking heatmap."}}
                else demandPoints=emptyList()
            }
            Surface(
                modifier = Modifier.size(48.dp).clickable {
                    current?.let { point ->
                        val ready = map ?: return@let
                        if (guidanceActive) {
                            // Camera follows the existing rider GPS state.
                            // Current rider position is shown as a blue marker.
                        }
                        else {
                            headingUpEnabled=true
                            ready.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(point).zoom(ready.cameraPosition.zoom.coerceAtLeast(16.0)).bearing(locationSync.bearingDegrees?.toDouble() ?: ready.cameraPosition.bearing).tilt(0.0).build()))
                        }
                    }
                },
                shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ayoo_navigation_icon),
                        contentDescription = "Recenter rider",
                        tint = AyooTheme.colors.info,
                        modifier = Modifier.size(19.dp).rotate(if (guidanceActive) 0f else ((locationSync.bearingDegrees ?: 0f) - (map?.cameraPosition?.bearing?.toFloat() ?: 0f)))
                    )
                }
            }
        }

        queuedDispatchBooking?.takeIf{!guidanceActive}?.let { queued ->
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 68.dp, vertical = 12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Next · ${queued.serviceLabel}", color = AyooTheme.colors.navigationActive, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(queued.pickupName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("${queued.referenceNo} · After current delivery", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }

        val sheetHeight by animateDpAsState(
            if (guidanceActive) 0.dp else if (sheetExpanded) minOf(maxHeight * 0.76f, if (sharedTrip != null) 540.dp else 280.dp) else 114.dp,
            label = "rider-sheet"
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .then(
                        if (activeOrder != null && !guidanceActive)
                        Modifier.wrapContentHeight().heightIn(max = maxHeight * 0.80f)
                    else if (!sheetExpanded && !guidanceActive) Modifier.wrapContentHeight()
                    else Modifier.height(sheetHeight)
                )
                .onSizeChanged { if (sheetHeightPx != it.height) sheetHeightPx = it.height }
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
            color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .then(if (!guidanceActive && (activeOrder != null || !sheetExpanded)) Modifier.wrapContentHeight() else Modifier.fillMaxSize())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (!sheetExpanded && activeOrder == null) 12.dp else 0.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(24.dp).clickable { sheetExpanded = !sheetExpanded }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 45.dp, height = 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
                }
                if (activeOrder == null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(9.dp).clip(CircleShape).background(if (isOnline) RiderGreen else MaterialTheme.colorScheme.outline))
                                Text(if (isOnline) "Online" else "Offline", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            if (!sheetExpanded) Text(if (!isOnline) "Not receiving jobs" else if (bookingsPaused) "Bookings paused" else "Ready for bookings", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        }
                        Button(onClick = { toggleOnlineStatus() }, enabled = !actionLoading,
                            modifier = Modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isOnline) RiderSuccessFilled else MaterialTheme.colorScheme.primary)) {
                            Text(if (actionLoading) "Wait…" else if (isOnline) "Go offline" else "Go online", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (!sheetExpanded && activeOrder == null) return@Surface
                if (sheetExpanded) {
                    sharedTrip?.let { RiderSharedTripOverview(it, sharedOrders, compact = true) }
                    Spacer(Modifier.height(if (activeOrder != null) 2.dp else 8.dp))
                }
                when {
                    activeOrder != null -> {
                        ActiveFoodDeliveryPanel(
                            showDetails = sheetExpanded,
                            detailsMaxHeight = activeDetailsMaxHeight,
                            order = activeOrder!!,
                            loading = actionLoading,
                            navigationActive = guidanceActive,
                            navigationStarting = guidanceStarting,
                            onChooseNavigation = { activeOrder?.let(::openDefaultNavigation) },
                            onNavigatePickup = { activeOrder?.let { navigateAddress("Pickup: ${it.store.name}", it.store.address, it.store.latitude, it.store.longitude) } },
                            onNavigateDelivery = { activeOrder?.let { navigateAddress("Deliver to customer", it.deliveryAddress, it.deliveryLatitude, it.deliveryLongitude) } },
                            onEndNavigation = { stopHomeGuidance() },
                            onCancel = {
                                releaseError = null
                                showCancelDialog = true
                            },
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
                    }
                    loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = RiderPinkDeep)
                    }
                    else -> {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Today's earnings", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    Text(pesoMap(dashboard?.stats?.todayEarnings ?: 0.0), color = MaterialTheme.colorScheme.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(dashboard?.stats?.todayDeliveries?.toString() ?: "0", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                    Text("Completed", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(if (!isOnline) "Go online to receive jobs." else if (bookingsPaused) "Bookings paused. Enable a service in Settings." else if (availableOrders.isEmpty()) availabilityMessage ?: "Waiting for nearby jobs." else "${availableOrders.size} ready jobs nearby", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                            OutlinedButton(onClick = onOpenJobs, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp)) {
                                Text("View jobs", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        if(guidanceActive)Surface(
            modifier=Modifier.align(Alignment.BottomEnd).padding(18.dp).size(52.dp).clickable{stopHomeGuidance()},
            shape=CircleShape,color=Color(0xFFC83E4D),shadowElevation = 2.dp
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
            releaseError = releaseError,
            onDismiss = { if (!actionLoading) showCancelDialog = false },
            onConfirm = { reason ->
                releaseError = null
                actionLoading = true
                scope.launch {
                    try {
                        RiderApiClient.cancelAssignedOrder(session.token!!, order.id, reason)
                        stopHomeGuidance()
                        ignoredOrderIds = ignoredOrderIds + order.id
                        showCancelDialog = false
                        refreshData(false)
                        onRefresh()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        releaseError = e.message?.takeIf { it.isNotBlank() }
                            ?: "Unable to release this booking. Check the order status before trying again."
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

private fun riderFreeMapStyle(dark: Boolean): String =
    if (dark) "https://tiles.openfreemap.org/styles/dark"
    else "https://tiles.openfreemap.org/styles/liberty"

internal fun createRiderFreeMapView(context: Context): MapView {
    // Explicitly lock to OpenGL. Auto-detection can choose Vulkan on modern phones,
    // which is unavailable in the OpenGL-only SDK flavor.
    MapLibre.getInstance(context, null, WellKnownTileServer.MapLibre, RenderingEngine.Type.OPENGL)
    // TextureView keeps the map visible beneath Compose bottom sheets and tab overlays.
    val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
    return MapView(context, options).apply { onCreate(null) }
}

// Forward lifecycle events to MapLibre when the rider switches tabs,
// opens a dialog, leaves for external navigation, or backgrounds the app.
// Merely calling onResume once at construction leaves the renderer stale.
@Composable
internal fun RiderFreeMapLifecycle(mapView: MapView) {
    val activity = LocalContext.current.findActivity()
    val owner = activity as? LifecycleOwner
    DisposableEffect(mapView, owner) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started) {
                    mapView.onStart()
                    started = true
                }
                Lifecycle.Event.ON_RESUME -> if (!resumed) {
                    if (!started) {
                        mapView.onStart()
                        started = true
                    }
                    mapView.onResume()
                    resumed = true
                }
                Lifecycle.Event.ON_PAUSE -> if (resumed) {
                    mapView.onPause()
                    resumed = false
                }
                Lifecycle.Event.ON_STOP -> if (started) {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                    mapView.onStop()
                    started = false
                }
                else -> Unit
            }
        }
        if (owner != null) {
            // LifecycleRegistry synchronizes the observer with the current state.
            owner.lifecycle.addObserver(observer)
        } else {
            // Fallback for a non-LifecycleOwner host.
            mapView.onStart()
            mapView.onResume()
            started = true
            resumed = true
        }
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
}

private fun addRiderMapDot(
    map: MapLibreMap, context: Context, point: LatLng, title: String, color: Int
): Marker {
    val bitmap = android.graphics.Bitmap.createBitmap(42, 42, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(21f, 21f, 17f, paint)
    paint.color = color
    canvas.drawCircle(21f, 21f, 13f, paint)
    return map.addMarker(MarkerOptions().position(point).title(title).icon(IconFactory.getInstance(context).fromBitmap(bitmap)))
}

private fun drawRiderHeatCircle(map: MapLibreMap, center: LatLng, radiusMeters: Double, color: Int) {
    val latOffset = radiusMeters / 111_320.0
    val lonOffset = radiusMeters / (111_320.0 * kotlin.math.cos(Math.toRadians(center.latitude)).coerceAtLeast(.05))
    val points = (0..32).map { step ->
        val angle = 2.0 * Math.PI * step / 32.0
        LatLng(center.latitude + latOffset * kotlin.math.sin(angle), center.longitude + lonOffset * kotlin.math.cos(angle))
    }
    map.addPolygon(PolygonOptions().addAll(points).fillColor(color).strokeColor(android.graphics.Color.TRANSPARENT))
}

internal fun configureLightweight2DMap(map: MapLibreMap) {
    map.uiSettings.isTiltGesturesEnabled = false
    map.uiSettings.isRotateGesturesEnabled = false
    map.uiSettings.isCompassEnabled = false
    map.uiSettings.isAttributionEnabled = true
}
private fun flattenMapCamera(map: MapLibreMap) {
    val current = map.cameraPosition
    if (current.tilt != 0.0) map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(current).tilt(0.0).build()))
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
    label: String? = null,
    description: String,
    active: Boolean = false,
    @DrawableRes iconRes: Int? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClickLabel = description, onClick = onClick),
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            val foreground = if (active) MaterialTheme.colorScheme.onPrimary else AyooTheme.colors.iconPrimary
            if (iconRes != null) {
                Icon(painterResource(iconRes), contentDescription = description, tint = foreground, modifier = Modifier.size(24.dp))
            } else if (label != null) {
                Text(label, color = foreground, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ActiveFoodDeliveryPanel(
    order: RiderOrder,
    showDetails: Boolean,
    detailsMaxHeight: androidx.compose.ui.unit.Dp,
    loading: Boolean,
    navigationActive: Boolean,
    navigationStarting: Boolean,
    onChooseNavigation: () -> Unit,
    onNavigatePickup: () -> Unit,
    onNavigateDelivery: () -> Unit,
    onEndNavigation: () -> Unit,
    onCancel: () -> Unit,
    onAction: () -> Unit
) {
    val goingToPickup = order.status == "rider_assigned"
    val primaryActionLabel = if (loading) "Updating…" else when (order.status) {
        "rider_assigned" -> if (order.fulfillmentMode == "smart_pabili") "SHOP & DELIVER" else "PICKUP ${order.orderNo.ayooOrderReference()}"
        "picked_up", "on_the_way" -> if (order.fulfillmentMode == "smart_pabili") "DELIVERY PROOF" else "Delivered"
        else -> "Update"
    }

    // The sheet now measures its content: no weight(1f) that creates a blank gap
    // between the drop-off address and the buttons. Collapsing hides details only.
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showDetails) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (goingToPickup) "Go to pickup" else "Deliver to customer",
                    color = RiderPinkDeep, fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
                Text(pesoMap(order.riderEarning), color = RiderPinkDeep, fontWeight = FontWeight.Bold, fontSize = 21.sp)
            }
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = detailsMaxHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RiderActiveRouteRow(
                    color = RiderPinkDeep,
                    label = "Pickup",
                    title = order.store.name,
                    address = order.store.address,
                    distance = "${formatRouteKm(order.riderToStoreKm)} from you",
                    onNavigate = onNavigatePickup
                )
                RiderActiveRouteRow(
                    color = RiderPurple,
                    label = "Drop-off",
                    title = order.customer.name.ifBlank { "Customer" },
                    address = order.deliveryAddress,
                    distance = "${formatRouteKm(order.storeToCustomerKm)} from pickup",
                    onNavigate = onNavigateDelivery
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RiderCircleAction(
                onClick = if (navigationActive) onEndNavigation else onChooseNavigation,
                enabled = !navigationStarting
            ) {
                if (navigationStarting) {
                    Text("…", color = RiderPinkDeep, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                } else if (navigationActive) {
                    Text("■", color = RiderPinkDeep, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ayoo_navigation_icon),
                        contentDescription = "Navigate",
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Button(
                onClick = onAction,
                enabled = !loading,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RiderPinkDeep)
            ) {
                Text(
                    primaryActionLabel,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (order.status == "rider_assigned") {
                Surface(
                    modifier = Modifier.size(52.dp).clickable(enabled = !loading, onClick = onCancel),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = .45f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ayoo_close),
                            contentDescription = "Cancel delivery",
                            modifier = Modifier.size(25.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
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
        modifier = Modifier.size(52.dp).clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = if (enabled) background else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun RiderActiveRouteRow(
    color: Color,
    label: String,
    title: String,
    address: String,
    distance: String,
    onNavigate: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(12.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(start = 10.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    distance, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                address + if (onNavigate != null) "  ↗" else "",
                color = if (onNavigate != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                modifier = if (onNavigate != null) Modifier.clickable(onClick = onNavigate) else Modifier,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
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
    val navigateAddress = rememberRiderAddressNavigation()
    val booking = offer.booking
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val mapBottomPadding = with(density) { 275.dp.roundToPx() }
    val mapView = remember(offer.id) { createRiderFreeMapView(context) }
    var offerMap by remember(offer.id) { mutableStateOf<MapLibreMap?>(null) }
    var offerStyleLoaded by remember(offer.id) { mutableStateOf(false) }
    var route by remember(offer.id, current) { mutableStateOf<List<LatLng>>(emptyList()) }
    val pickup = if (booking.pickupLatitude != null && booking.pickupLongitude != null) LatLng(booking.pickupLatitude, booking.pickupLongitude) else null
    val dropoff = if (booking.dropoffLatitude != null && booking.dropoffLongitude != null) LatLng(booking.dropoffLatitude, booking.dropoffLongitude) else null

    RiderFreeMapLifecycle(mapView)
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
    LaunchedEffect(offerMap, darkMap) {
        offerStyleLoaded = false
        offerMap?.setStyle(riderFreeMapStyle(darkMap)) { offerStyleLoaded = true }
    }
    LaunchedEffect(offerMap, offerStyleLoaded, current, pickup, dropoff, route) {
        val ready = offerMap ?: return@LaunchedEffect
        if (!offerStyleLoaded) return@LaunchedEffect
        configureLightweight2DMap(ready)
        ready.clear()
        ready.setPadding(0, 0, 0, mapBottomPadding)
        current?.let { addRiderMapDot(ready, context, it, "My location", android.graphics.Color.rgb(26, 115, 232)) }
        pickup?.let { addRiderMapDot(ready, context, it, booking.pickupName, android.graphics.Color.rgb(229, 32, 143)) }
        dropoff?.let { addRiderMapDot(ready, context, it, booking.dropoffName, android.graphics.Color.rgb(123, 80, 220)) }
        if (route.size > 1) ready.addPolyline(PolylineOptions().addAll(route).color(android.graphics.Color.rgb(66,133,244)).width(14f))
        val points = listOfNotNull(current, pickup, dropoff)
        if (points.size > 1) runCatching {
            ready.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().apply { points.forEach(::include) }.build(), 130))
        } else points.firstOrNull()?.let { ready.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 15.0)) }
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // Match the proven Jobs > Details > View map template so the action
            // row stays fully visible on short phones and above gesture controls.
            val bookingSheetBottomGap = (maxHeight * 0.12f).coerceIn(72.dp, 110.dp)
            AndroidView(
                factory = { mapView.apply { getMapAsync { ready -> offerMap=ready;ready.uiSettings.isAttributionEnabled=true;ready.uiSettings.isCompassEnabled=false;ready.uiSettings.isZoomGesturesEnabled=true } } },
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                modifier=Modifier.fillMaxWidth().padding(14.dp),
                color=AyooTheme.colors.surfaceElevated.copy(alpha=.94f),shape=RoundedCornerShape(12.dp),shadowElevation = 2.dp
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text(if(offer.targetState=="queued") "Next delivery offer" else "Incoming booking",color=MaterialTheme.colorScheme.onSurface,fontSize=22.sp,fontWeight=FontWeight.Bold)
                    Text("Review pickup and drop-off",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp)
                }
            }
            Surface(
                modifier=Modifier.align(Alignment.BottomCenter).padding(start=7.dp,end=7.dp,bottom=bookingSheetBottomGap).fillMaxWidth(),
                shape=RoundedCornerShape(12.dp),
                color=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface,shadowElevation = 2.dp
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=9.dp),
                    verticalArrangement=Arrangement.spacedBy(4.dp)
                ) {
                    offer.sharedTripSummary?.let { Text(it, color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, fontSize = 14.sp,maxLines=1,overflow=TextOverflow.Ellipsis) }
                    Text("${booking.serviceLabel} • ${formatRouteKm(booking.totalRouteKm)} total",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp,fontWeight=FontWeight.SemiBold)
                    RiderCompactRouteRow(RiderPinkDeep,booking.pickupName,booking.pickupAddress,formatRouteKm(booking.riderToPickupKm),
                            onNavigate = { navigateAddress("Pickup: ${booking.pickupName}",booking.pickupAddress,booking.pickupLatitude,booking.pickupLongitude) })
                    RiderCompactRouteRow(RiderPurple,booking.dropoffName.ifBlank{"Customer"},booking.dropoffAddress,formatRouteKm(booking.pickupToDropoffKm),
                            onNavigate = { navigateAddress("Deliver to customer",booking.dropoffAddress,booking.dropoffLatitude,booking.dropoffLongitude) })
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Text("You earn",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=16.sp)
                        Text(pesoMap(booking.riderEarning),color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.Bold,fontSize=28.sp)
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick=onIgnore,enabled=!loading,modifier=Modifier.weight(1f).heightIn(min = 52.dp),shape=RoundedCornerShape(11.dp)){Text("Decline",fontSize=16.sp,fontWeight=FontWeight.SemiBold)}
                        Button(onClick=onAccept,enabled=!loading&&seconds>0,modifier=Modifier.weight(1f).heightIn(min = 52.dp),shape=RoundedCornerShape(11.dp),colors=ButtonDefaults.buttonColors(containerColor=RiderPinkDeep)){
                            Text(if(loading)"Accepting…" else "Accept • ${seconds}s",fontWeight=FontWeight.SemiBold,fontSize=16.sp)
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
    releaseError: String?,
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
        title = { Text("Release booking?", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (releaseError != null) {
                    Text(releaseError, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }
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
            Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(distance, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

@Composable
private fun RiderMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val navigateAddress = rememberRiderAddressNavigation()
    val darkMap = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val mapBottomPadding = with(density) { 275.dp.roundToPx() }
    val mapView = remember(order.id) { createRiderFreeMapView(context) }
    var map by remember(order.id) { mutableStateOf<MapLibreMap?>(null) }
    var jobStyleLoaded by remember(order.id) { mutableStateOf(false) }
    var route by remember(order.id, current) { mutableStateOf<List<LatLng>>(emptyList()) }
    val pickup = if (order.store.latitude != null && order.store.longitude != null) LatLng(order.store.latitude, order.store.longitude) else null
    val dropoff = if (order.deliveryLatitude != null && order.deliveryLongitude != null) LatLng(order.deliveryLatitude, order.deliveryLongitude) else null

    RiderFreeMapLifecycle(mapView)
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
    LaunchedEffect(map, darkMap) {
        jobStyleLoaded = false
        map?.setStyle(riderFreeMapStyle(darkMap)) { jobStyleLoaded = true }
    }
    LaunchedEffect(map, jobStyleLoaded, current, pickup, dropoff, route) {
        val ready = map ?: return@LaunchedEffect
        if (!jobStyleLoaded) return@LaunchedEffect
        configureLightweight2DMap(ready)
        ready.clear()
        ready.setPadding(0, 0, 0, mapBottomPadding)
        current?.let { addRiderMapDot(ready, context, it, "My location", android.graphics.Color.rgb(26, 115, 232)) }
        pickup?.let { addRiderMapDot(ready, context, it, order.store.name, android.graphics.Color.rgb(229, 32, 143)) }
        dropoff?.let { addRiderMapDot(ready, context, it, "Drop-off", android.graphics.Color.rgb(123, 80, 220)) }
        if (route.size > 1) ready.addPolyline(PolylineOptions().addAll(route).color(android.graphics.Color.rgb(66, 133, 244)).width(14f))
        val points = listOfNotNull(current, pickup, dropoff)
        if (points.size > 1) runCatching {
            ready.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().apply { points.forEach(::include) }.build(), 150))
        } else points.firstOrNull()?.let { ready.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 15.0)) }
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val bookingSheetBottomGap = (maxHeight * 0.12f).coerceIn(72.dp, 110.dp)
            AndroidView(factory = { mapView.apply { getMapAsync { ready -> map = ready; ready.uiSettings.isAttributionEnabled = true; ready.uiSettings.isCompassEnabled = false } } }, modifier = Modifier.fillMaxSize())
            Surface(modifier = Modifier.fillMaxWidth().padding(14.dp), color = AyooTheme.colors.surfaceElevated.copy(alpha = .94f), shape = RoundedCornerShape(12.dp), shadowElevation = 2.dp) {
                Column(Modifier.padding(15.dp)) {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Review the full route before accepting", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
            Surface(modifier = Modifier.align(Alignment.BottomCenter).padding(start = 7.dp, end = 7.dp, bottom = bookingSheetBottomGap).fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Food delivery • ${formatRouteKm(order.totalRouteKm)} total", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    RiderCompactRouteRow(RiderPinkDeep, order.store.name, order.store.address, formatRouteKm(order.riderToStoreKm),
                        onNavigate = { navigateAddress("Pickup: ${order.store.name}",order.store.address,order.store.latitude,order.store.longitude) })
                    RiderCompactRouteRow(RiderPurple, order.customer.name.ifBlank { "Customer" }, order.deliveryAddress, formatRouteKm(order.storeToCustomerKm),
                        onNavigate = { navigateAddress("Deliver to customer",order.deliveryAddress,order.deliveryLatitude,order.deliveryLongitude) })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if(order.statusLabel.startsWith("Additional delivery")) Text(order.statusLabel, color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, fontSize = 14.sp)
                        Text("You earn", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Text(pesoMap(order.riderEarning), color = RiderPinkDeep, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = !loading, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(11.dp)) { Text(dismissLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        Button(onClick = onAccept, enabled = !loading && order.canAccept, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = RiderPinkDeep)) { Text(if (loading) "Accepting…" else "Accept", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderCompactRouteRow(color: Color, title: String, address: String, distance: String, onNavigate: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(horizontal = 8.dp).weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address + if(onNavigate!=null) "  ↗" else "", color = if(onNavigate!=null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if(onNavigate!=null) FontWeight.SemiBold else FontWeight.Normal,
                modifier=if(onNavigate!=null) Modifier.clickable(onClick=onNavigate) else Modifier,
                fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(distance, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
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
    val native=runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$destination&mode=l")).setPackage("com.google.android.apps.maps"));true }.getOrDefault(false)
    if(native)return true
    val web=if(latitude!=null&&longitude!=null)Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=two-wheeler&dir_action=navigate") else Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(address)}&travelmode=two-wheeler&dir_action=navigate")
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
